/*
 * This file is part of the Meeds project (https://meeds.io/).
 *
 * Copyright (C) 2026 Meeds Association contact@meeds.io
 *
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU Lesser General Public
 * License as published by the Free Software Foundation; either
 * version 3 of the License, or (at your option) any later version.
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the GNU
 * Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with this program; if not, write to the Free Software Foundation,
 * Inc., 51 Franklin Street, Fifth Floor, Boston, MA  02110-1301, USA.
 */
package io.meeds.poll.service;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.junit.jupiter.SpringExtension;

import org.exoplatform.services.security.Identity;

import io.meeds.kernel.test.KernelExtension;
import io.meeds.poll.BasePollTest;
import io.meeds.poll.dao.PollDAO;
import io.meeds.poll.dao.PollOptionDAO;
import io.meeds.poll.dao.PollVoteDAO;
import io.meeds.poll.entity.PollEntity;
import io.meeds.poll.model.Poll;
import io.meeds.poll.model.PollOption;
import io.meeds.poll.utils.PollUtils;
import io.meeds.spring.AvailableIntegration;

/**
 * Who manages a poll and who sees its results, on the real database and the
 * real spaces: the creator of the poll, a manager of its space and a platform
 * administrator manage it; the results are seen once the poll has ended, by
 * who voted, and by who manages it.
 */
@ExtendWith({ SpringExtension.class, KernelExtension.class })
@SpringBootApplication(scanBasePackages = {
  BasePollTest.MODULE_NAME,
  AvailableIntegration.KERNEL_TEST_MODULE,
  AvailableIntegration.JPA_MODULE,
  AvailableIntegration.LIQUIBASE_MODULE,
})
@EnableJpaRepositories(basePackages = BasePollTest.MODULE_NAME)
@TestPropertySource(properties = {
  "spring.liquibase.change-log=" + BasePollTest.CHANGELOG_PATH,
})
public class PollServiceResultsRightsTest extends BasePollTest { // NOSONAR

  @Autowired
  private PollService   pollService;

  @Autowired
  private PollDAO       pollDAO;

  @Autowired
  private PollOptionDAO pollOptionDAO;

  @Autowired
  private PollVoteDAO   pollVoteDAO;

  @AfterEach
  @Override
  public void afterEach() {
    pollVoteDAO.deleteAll();
    pollOptionDAO.deleteAll();
    pollDAO.deleteAll();
    super.afterEach();
  }

  @Test
  public void whoManagesAPoll() throws Exception {
    // testuser1 creates the poll and is a plain member of its space, testuser2 is another plain member,
    // testuser3 is not a member; root created the space and manages it
    Poll poll = createPoll();
    Identity creator = new Identity(TESTUSER_1);
    Identity member = new Identity(TESTUSER_2);
    Identity outsider = new Identity(TESTUSER_3);
    assertTrue(pollService.canManagePoll(poll, creator), "the creator manages the poll, even as a plain member");
    assertFalse(pollService.canManagePoll(poll, member), "a plain member who did not create the poll does not");
    assertFalse(pollService.canManagePoll(poll, outsider), "nor does someone who is not a member of its space");

    // A manager of the space of the poll who did not create it
    spaceService.setManager(space, TESTUSER_2, true);
    assertTrue(pollService.canManagePoll(poll, member), "a manager of the space of the poll manages it");
    assertFalse(pollService.canManagePoll(poll, outsider), "a manager of the space does not make the others managers");

    // The platform administrator, who is neither member nor manager of the space, is a super manager
    spaceService.removeMember(space, "root");
    assertTrue(pollService.canManagePoll(poll, new Identity("root")), "a super manager manages the poll without being a member");
  }

  @Test
  public void aPollOfAnotherSpaceIsManagedByItsOwnSpaceOnly() throws Exception {
    // testuser2 manages the space of the poll, not another one: the space is the one of the poll, never another
    spaceService.setManager(space, TESTUSER_2, true);
    Poll poll = createPoll();
    org.exoplatform.social.core.space.model.Space otherSpace = createSpace("otherSpacePoll" + System.nanoTime(), TESTUSER_1);
    Poll otherPoll = createPoll(otherSpace.getId());

    assertTrue(pollService.canManagePoll(poll, new Identity(TESTUSER_2)));
    assertFalse(pollService.canManagePoll(otherPoll, new Identity(TESTUSER_2)), "managing a space does not manage the polls of another");
  }

  @Test
  public void whoSeesTheResultsOfAnOpenPoll() throws Exception {
    Poll poll = createPoll();
    Identity creator = new Identity(TESTUSER_1);
    Identity member = new Identity(TESTUSER_2);
    Identity outsider = new Identity(TESTUSER_3);

    // Nobody voted: only who manages the poll sees the results
    assertTrue(pollService.canSeeResults(poll, creator), "the creator sees the results, voted or not");
    assertFalse(pollService.canSeeResults(poll, member), "a member who has not voted does not");
    assertFalse(pollService.canSeeResults(poll, outsider), "nor does someone who is not a member");

    // Voting shows them, removing the vote hides them again
    pollService.updateVote(poll.getId(), List.of(optionIds(poll).get(0)), member);
    assertTrue(pollService.canSeeResults(poll, member), "a member who voted sees the results");
    assertFalse(pollService.canSeeResults(poll, outsider), "the vote of a member shows nothing to another");
    pollService.updateVote(poll.getId(), List.of(), member);
    assertFalse(pollService.canSeeResults(poll, member), "removing the vote hides the results again");

    // A manager of the space, and the platform administrator
    spaceService.setManager(space, TESTUSER_2, true);
    assertTrue(pollService.canSeeResults(poll, member), "a manager of the space sees the results without voting");
    spaceService.removeMember(space, "root");
    assertTrue(pollService.canSeeResults(poll, new Identity("root")), "a super manager sees the results without voting");
  }

  @Test
  public void anEndedPollShowsItsResultsToEveryone() throws Exception {
    Poll poll = createPoll();
    Identity member = new Identity(TESTUSER_2);
    Identity outsider = new Identity(TESTUSER_3);

    // One minute before the end: the poll is open
    setEndDate(poll, new Date(System.currentTimeMillis() + 60_000L));
    assertFalse(pollService.canSeeResults(getPoll(poll), member), "an open poll shows nothing to a member who did not vote");

    // Just after the end, and a minute after it: the poll has ended
    setEndDate(poll, new Date());
    assertTrue(pollService.canSeeResults(getPoll(poll), member), "the poll ends at its end date");
    setEndDate(poll, new Date(System.currentTimeMillis() - 60_000L));
    assertTrue(pollService.canSeeResults(getPoll(poll), member), "an ended poll shows its results to a member who did not vote");
    assertTrue(pollService.canSeeResults(getPoll(poll), outsider),
               "the end alone opens the results: reading the poll is checked elsewhere");
  }

  private Poll createPoll() throws IllegalAccessException {
    return createPoll(space.getId());
  }

  private Poll createPoll(String spaceId) throws IllegalAccessException {
    Poll poll = new Poll();
    poll.setQuestion("q1");
    poll.setDurationType(PollUtils.ONE_WEEK_DURATION);
    List<PollOption> options = new ArrayList<>();
    for (int i = 1; i <= 2; i++) {
      PollOption option = new PollOption();
      option.setDescription("option" + i);
      options.add(option);
    }
    return pollService.createPoll(poll, options, spaceId, "message", new Identity(TESTUSER_1), new ArrayList<>());
  }

  private List<Long> optionIds(Poll poll) throws IllegalAccessException {
    return pollService.getPollOptionsByPollId(poll.getId(), new Identity(TESTUSER_1)).stream().map(PollOption::getId).toList();
  }

  private void setEndDate(Poll poll, Date endDate) {
    PollEntity entity = pollDAO.findById(poll.getId()).orElseThrow();
    entity.setEndDate(endDate);
    pollDAO.save(entity);
  }

  private Poll getPoll(Poll poll) throws Exception {
    return pollService.getPollById(poll.getId(), new Identity(TESTUSER_1));
  }
}
