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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.spy;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.util.AopTestUtils;
import org.springframework.test.util.ReflectionTestUtils;

import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.commons.utils.CommonsUtils;
import org.exoplatform.services.listener.Event;
import org.exoplatform.services.listener.Listener;
import org.exoplatform.services.listener.ListenerService;
import org.exoplatform.services.security.Identity;
import org.exoplatform.services.security.MembershipEntry;
import org.exoplatform.social.core.manager.ActivityManager;

import io.meeds.kernel.test.KernelExtension;
import io.meeds.poll.BasePollTest;
import io.meeds.poll.dao.PollDAO;
import io.meeds.poll.dao.PollOptionDAO;
import io.meeds.poll.dao.PollVoteDAO;
import io.meeds.poll.entity.PollEntity;
import io.meeds.poll.entity.PollVoteEntity;
import io.meeds.poll.model.Poll;
import io.meeds.poll.model.PollOption;
import io.meeds.poll.model.PollOptionView;
import io.meeds.poll.model.PollView;
import io.meeds.poll.model.PollVote;
import io.meeds.poll.model.PollVoteConflictException;
import io.meeds.poll.storage.PollStorage;
import io.meeds.poll.utils.PollUtils;
import io.meeds.spring.AvailableIntegration;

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
public class PollServiceUpdateVoteTest extends BasePollTest { // NOSONAR

  /** The vote events received, as "event:user", in the order they were broadcast. */
  private static final List<String> EVENTS = new ArrayList<>();

  /** The listener service the recorder listens to: the one the service broadcasts on. */
  private static ListenerService    listenedService;

  @Autowired
  private PollService               pollService;

  @Autowired
  private ActivityManager           activityManager;

  @Autowired
  private PollDAO                   pollDAO;

  @Autowired
  private PollOptionDAO             pollOptionDAO;

  @Autowired
  private PollVoteDAO               pollVoteDAO;

  private Identity                  voter;

  @BeforeEach
  public void listenToVoteEvents() {
    ListenerService listenerService = CommonsUtils.getService(ListenerService.class);
    if (listenedService != listenerService) {
      // The listener service keeps its listeners: added once per service instance
      Listener<String, Poll> recorder = new Listener<>() {
        @Override
        public void onEvent(Event<String, Poll> event) {
          EVENTS.add(event.getEventName() + ":" + event.getSource());
        }
      };
      listenerService.addListener(PollUtils.VOTE_POLL, recorder);
      listenerService.addListener(PollUtils.REMOVE_VOTE, recorder);
      listenedService = listenerService;
    }
    EVENTS.clear();
    voter = new Identity(TESTUSER_2);
  }

  @AfterEach
  @Override
  public void afterEach() {
    pollVoteDAO.deleteAll();
    pollOptionDAO.deleteAll();
    pollDAO.deleteAll();
    super.afterEach();
  }

  @Test
  public void aFirstVoteEarnsThePointsOnce() throws Exception {
    Poll poll = createPoll(false, 3);
    List<Long> options = optionIds(poll);

    PollView view = pollService.updateVote(poll.getId(), List.of(options.get(0)), voter);

    assertEquals(List.of(PollUtils.VOTE_POLL + ":" + TESTUSER_2), EVENTS);
    assertEquals(List.of(options.get(0)), selection(poll));
    // The answer is the poll as the voter now sees it, with no second request
    assertEquals(List.of(true, false, false), view.getOptions().stream().map(PollOptionView::getVoted).toList());
  }

  @Test
  public void changingTheOptionBroadcastsNothing() throws Exception {
    Poll poll = createPoll(false, 3);
    List<Long> options = optionIds(poll);
    pollService.updateVote(poll.getId(), List.of(options.get(0)), voter);
    EVENTS.clear();

    pollService.updateVote(poll.getId(), List.of(options.get(1)), voter);

    assertEquals(List.of(), EVENTS);
    assertEquals(List.of(options.get(1)), selection(poll));
  }

  @Test
  public void anEmptySelectionRemovesTheVote() throws Exception {
    Poll poll = createPoll(true, 3);
    List<Long> options = optionIds(poll);
    pollService.updateVote(poll.getId(), List.of(options.get(0), options.get(2)), voter);
    EVENTS.clear();

    pollService.updateVote(poll.getId(), List.of(), voter);

    assertEquals(List.of(PollUtils.REMOVE_VOTE + ":" + TESTUSER_2), EVENTS);
    assertEquals(List.of(), selection(poll));
  }

  @Test
  public void anEmptySelectionWithoutAVoteChangesNothing() throws Exception {
    Poll poll = createPoll(true, 2);

    pollService.updateVote(poll.getId(), List.of(), voter);

    // No vote before, none after: no points earned, no vote removed
    assertEquals(List.of(), EVENTS);
    assertEquals(0, pollVoteDAO.count());
  }

  @Test
  public void aChangeTouchesOnlyTheVotesOfTheVoterOnThePoll() throws Exception {
    Poll poll = createPoll(false, 2);
    Poll otherPoll = createPoll(false, 2);
    List<Long> options = optionIds(poll);
    Identity otherVoter = new Identity(TESTUSER_1);
    pollService.updateVote(poll.getId(), List.of(options.get(0)), otherVoter);
    pollService.updateVote(poll.getId(), List.of(options.get(0)), voter);
    pollService.updateVote(otherPoll.getId(), List.of(optionIds(otherPoll).get(0)), voter);

    pollService.updateVote(poll.getId(), List.of(options.get(1)), voter);

    // The other voter keeps the option the voter left, and the voter keeps their vote on the other poll
    assertEquals(List.of(options.get(1)), selection(poll));
    assertEquals(List.of(options.get(0)),
                 pollService.getPollView(poll.getId(), otherVoter)
                            .getOptions()
                            .stream()
                            .filter(PollOptionView::getVoted)
                            .map(PollOptionView::getId)
                            .toList());
    assertEquals(List.of(optionIds(otherPoll).get(0)), selection(otherPoll));
  }

  @Test
  public void theSameSelectionChangesNothing() throws Exception {
    Poll poll = createPoll(false, 2);
    List<Long> options = optionIds(poll);
    pollService.updateVote(poll.getId(), List.of(options.get(0)), voter);
    long voteId = pollVoteDAO.findAll().get(0).getId();
    EVENTS.clear();

    pollService.updateVote(poll.getId(), List.of(options.get(0)), voter);

    assertEquals(List.of(), EVENTS);
    // The vote is kept, not deleted and inserted again
    assertEquals(List.of(voteId), pollVoteDAO.findAll().stream().map(v -> v.getId()).toList());
  }

  @Test
  public void aMultipleAnswersPollKeepsSeveralOptions() throws Exception {
    Poll poll = createPoll(true, 3);
    List<Long> options = optionIds(poll);
    pollService.updateVote(poll.getId(), List.of(options.get(0), options.get(1)), voter);

    pollService.updateVote(poll.getId(), List.of(options.get(1), options.get(2)), voter);

    assertEquals(List.of(options.get(1), options.get(2)), selection(poll));
    assertEquals(List.of(PollUtils.VOTE_POLL + ":" + TESTUSER_2), EVENTS);
  }

  @Test
  public void aSingleChoicePollRefusesSeveralOptions() throws Exception {
    Poll poll = createPoll(false, 3);
    List<Long> options = optionIds(poll);

    IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                                              () -> pollService.updateVote(poll.getId(), options.subList(0, 2), voter));

    assertEquals("poll.vote.single", e.getMessage());
    assertEquals(List.of(), selection(poll));
    // The same option twice is one option
    pollService.updateVote(poll.getId(), List.of(options.get(0), options.get(0)), voter);
    assertEquals(List.of(options.get(0)), selection(poll));
  }

  @Test
  public void anOptionOfAnotherPollIsRefused() throws Exception {
    Poll poll = createPoll(true, 2);
    Poll otherPoll = createPoll(true, 2);
    List<Long> selection = List.of(optionIds(poll).get(0), optionIds(otherPoll).get(0));

    IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                                              () -> pollService.updateVote(poll.getId(), selection, voter));

    assertEquals("poll.options.unknown", e.getMessage());
    assertEquals(0, pollVoteDAO.count());
    // No selection at all is refused the same way: an empty list removes the vote
    e = assertThrows(IllegalArgumentException.class, () -> pollService.updateVote(poll.getId(), null, voter));
    assertEquals("poll.options.unknown", e.getMessage());
    // A missing option in the list too, before it could fail on the copy of the selection
    List<Long> withAMissingOption = Arrays.asList(optionIds(poll).get(0), null);
    e = assertThrows(IllegalArgumentException.class, () -> pollService.updateVote(poll.getId(), withAMissingOption, voter));
    assertEquals("poll.options.unknown", e.getMessage());
  }

  @Test
  public void anEndedPollRefusesAnyChange() throws Exception {
    Poll poll = createPoll(false, 2);
    List<Long> options = optionIds(poll);
    pollService.updateVote(poll.getId(), List.of(options.get(0)), voter);
    PollEntity entity = pollDAO.findById(poll.getId()).orElseThrow();
    entity.setEndDate(new Date(System.currentTimeMillis() - 1000L));
    pollDAO.save(entity);
    EVENTS.clear();

    IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                                              () -> pollService.updateVote(poll.getId(), List.of(), voter));

    assertEquals("poll.closed", e.getMessage());
    assertEquals(List.of(options.get(0)), selection(poll));
    assertEquals(List.of(), EVENTS);
  }

  @Test
  public void aRemovalHidesTheResultsAgainFromAMemberButNotFromTheCreator() throws Exception {
    Poll poll = createPoll(false, 2);
    List<Long> options = optionIds(poll);
    Identity creator = new Identity(TESTUSER_1);

    PollView afterTheVote = pollService.updateVote(poll.getId(), List.of(options.get(0)), voter);
    assertTrue(afterTheVote.isResultsVisible());
    assertEquals(1, afterTheVote.getTotalVoters());
    assertEquals(1, afterTheVote.getOptions().get(0).getVotes());

    // The answer to the removal is the poll as the member now sees it: no counts left
    PollView afterTheRemoval = pollService.updateVote(poll.getId(), List.of(), voter);
    assertFalse(afterTheRemoval.isResultsVisible());
    assertNull(afterTheRemoval.getTotalVoters());
    afterTheRemoval.getOptions().forEach(option -> assertNull(option.getVotes()));
    assertEquals(List.of(false, false), afterTheRemoval.getOptions().stream().map(PollOptionView::getVoted).toList());

    // The creator removes their own vote and still sees the results
    pollService.updateVote(poll.getId(), List.of(options.get(1)), creator);
    PollView creatorAfterTheRemoval = pollService.updateVote(poll.getId(), List.of(), creator);
    assertTrue(creatorAfterTheRemoval.isResultsVisible());
    assertEquals(0, creatorAfterTheRemoval.getTotalVoters());
    assertEquals(0, creatorAfterTheRemoval.getOptions().get(1).getVotes());
  }

  @Test
  public void aPostStillScheduledRefusesAnyVote() throws Exception {
    Poll poll = createPoll(false, 2, System.currentTimeMillis() + 3_600_000L);
    List<Long> options = optionIds(poll);

    IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                                              () -> pollService.updateVote(poll.getId(), List.of(options.get(0)), voter));
    assertEquals("poll.notPublished", e.getMessage());
    // Refused before anything is written: the vote is not stored, even for a moment
    assertEquals(0, pollVoteDAO.count());
    // A removal is refused the same way
    e = assertThrows(IllegalArgumentException.class, () -> pollService.updateVote(poll.getId(), List.of(), voter));
    assertEquals("poll.notPublished", e.getMessage());
    assertEquals(0, pollVoteDAO.count());
    assertEquals(List.of(), EVENTS);

    // Once the post is published, the vote goes through
    activityManager.publishScheduledActivity(String.valueOf(poll.getActivityId()));
    pollService.updateVote(poll.getId(), List.of(options.get(0)), voter);
    assertEquals(List.of(options.get(0)), selection(poll));
  }

  @Test
  public void aPostStillScheduledKeepsTheVoteItAlreadyHas() throws Exception {
    Poll poll = createPoll(false, 2, System.currentTimeMillis() + 3_600_000L);
    // A vote that is already there: the service itself refuses to create one on a scheduled post
    PollVoteEntity existing = new PollVoteEntity();
    existing.setPollOption(pollOptionDAO.findById(optionIds(poll).get(0)).orElseThrow());
    existing.setVoterId(Long.parseLong(user2Identity.getId()));
    existing.setVoteDate(new Date());
    pollVoteDAO.save(existing);

    IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                                              () -> pollService.updateVote(poll.getId(), List.of(), voter));

    assertEquals("poll.notPublished", e.getMessage());
    // The removal is refused before it deletes the vote, and no points are cancelled
    assertEquals(1, pollVoteDAO.count());
    assertEquals(List.of(), EVENTS);
  }

  @Test
  public void aPollWhoseActivityIsGoneIsNotScheduled() throws Exception {
    Poll poll = createPoll(false, 2, System.currentTimeMillis() + 3_600_000L);
    activityManager.deleteActivity(String.valueOf(poll.getActivityId()));
    List<Long> options = optionIds(poll);

    pollService.updateVote(poll.getId(), List.of(options.get(0)), voter);

    // Nothing says the post is scheduled: the vote goes through
    assertEquals(List.of(options.get(0)), selection(poll));
  }

  @Test
  public void aRefusalOfAccessComesBeforeAnyOtherRefusal() throws Exception {
    Identity outsider = new Identity(TESTUSER_3);
    Identity administrator = new Identity(TESTUSER_3, List.of(new MembershipEntry("/platform/administrators")));
    // On a scheduled post, a user who is not a member never learns it is scheduled, whether they vote or remove a vote
    Poll scheduled = createPoll(false, 2, System.currentTimeMillis() + 3_600_000L);
    for (List<Long> selection : List.of(List.of(optionIds(scheduled).get(0)), List.<Long> of())) {
      assertThrows(ObjectNotFoundException.class, () -> pollService.updateVote(scheduled.getId(), selection, outsider));
      assertThrows(IllegalAccessException.class, () -> pollService.updateVote(scheduled.getId(), selection, administrator));
    }
    // A user who is not a member removes nothing: refused, the vote of a member stays and no points are cancelled
    Poll poll = createPoll(false, 2);
    pollService.updateVote(poll.getId(), List.of(optionIds(poll).get(0)), voter);
    EVENTS.clear();
    assertThrows(ObjectNotFoundException.class, () -> pollService.updateVote(poll.getId(), List.of(), outsider));
    assertThrows(IllegalAccessException.class, () -> pollService.updateVote(poll.getId(), List.of(), administrator));
    assertEquals(1, pollVoteDAO.count());
    assertEquals(List.of(), EVENTS);
  }

  @Test
  public void onlyAMemberOfTheSpaceOfThePollCanVote() throws Exception {
    Poll poll = createPoll(false, 2);
    List<Long> selection = List.of(optionIds(poll).get(0));
    // Not a member and not allowed to view the poll: its existence is not revealed
    Identity outsider = new Identity(TESTUSER_3);
    assertThrows(ObjectNotFoundException.class, () -> pollService.updateVote(poll.getId(), selection, outsider));
    // An administrator views the poll, but is not a member of its space
    Identity administrator = new Identity(TESTUSER_3, List.of(new MembershipEntry("/platform/administrators")));
    assertThrows(IllegalAccessException.class, () -> pollService.updateVote(poll.getId(), selection, administrator));
    // An absent poll
    assertThrows(ObjectNotFoundException.class, () -> pollService.updateVote(Long.MAX_VALUE, selection, voter));
    assertEquals(0, pollVoteDAO.count());
    assertTrue(EVENTS.isEmpty());
  }

  @Test
  public void aWriteFailingMidwayCommitsNothing() throws Exception {
    Poll poll = createPoll(false, 2);
    List<Long> options = optionIds(poll);
    pollService.updateVote(poll.getId(), List.of(options.get(0)), voter);
    long firstVoteId = pollVoteDAO.findAll().get(0).getId();
    EVENTS.clear();
    // The insert of the new option fails, after the delete of the old one
    Object service = AopTestUtils.getTargetObject(pollService);
    PollStorage pollStorage = (PollStorage) ReflectionTestUtils.getField(service, "pollStorage");
    // The storage is a proxy (exception translation of @Repository): the spy wraps its target
    PollStorage failingStorage = spy(AopTestUtils.<PollStorage> getUltimateTargetObject(pollStorage));
    doThrow(new IllegalStateException("insert refused")).when(failingStorage).createPollVote(any(PollVote.class));
    ReflectionTestUtils.setField(service, "pollStorage", failingStorage);
    try {
      assertThrows(IllegalStateException.class, () -> pollService.updateVote(poll.getId(), List.of(options.get(1)), voter));
    } finally {
      ReflectionTestUtils.setField(service, "pollStorage", pollStorage);
    }

    // The delete is rolled back with the insert: the first vote is still there, and nothing was broadcast
    assertEquals(List.of(firstVoteId), pollVoteDAO.findAll().stream().map(v -> v.getId()).toList());
    assertEquals(List.of(), EVENTS);
  }

  @Test
  public void aVoteSentTwiceAtOnceIsAConflict() throws Exception {
    Poll poll = createPoll(false, 2);
    List<Long> options = optionIds(poll);
    // The first request committed its vote on the option
    pollService.updateVote(poll.getId(), List.of(options.get(0)), voter);
    long firstVoteId = pollVoteDAO.findAll().get(0).getId();
    EVENTS.clear();
    // The second one read the selection before that commit: it saw no vote and inserts the same one
    Object service = AopTestUtils.getTargetObject(pollService);
    PollStorage pollStorage = (PollStorage) ReflectionTestUtils.getField(service, "pollStorage");
    PollStorage lateStorage = spy(AopTestUtils.<PollStorage> getUltimateTargetObject(pollStorage));
    doReturn(List.of()).when(lateStorage).getVotedOptionIds(anyLong(), anyLong());
    ReflectionTestUtils.setField(service, "pollStorage", lateStorage);
    try {
      // The unique key of the database refuses the duplicate
      PollVoteConflictException e = assertThrows(PollVoteConflictException.class,
                                                 () -> pollService.updateVote(poll.getId(), List.of(options.get(0)), voter));
      assertEquals("poll.vote.conflict", e.getMessage());
    } finally {
      ReflectionTestUtils.setField(service, "pollStorage", pollStorage);
    }

    assertEquals(List.of(firstVoteId), pollVoteDAO.findAll().stream().map(v -> v.getId()).toList());
    assertEquals(List.of(), EVENTS);
  }

  private Poll createPoll(boolean multipleAnswers, int optionsCount) throws IllegalAccessException {
    return createPoll(multipleAnswers, optionsCount, null);
  }

  private Poll createPoll(boolean multipleAnswers, int optionsCount, Long publicationStartTime) throws IllegalAccessException {
    Poll poll = new Poll();
    poll.setQuestion("q1");
    poll.setDurationType(PollUtils.ONE_WEEK_DURATION);
    poll.setMultipleAnswers(multipleAnswers);
    List<PollOption> options = new ArrayList<>();
    for (int i = 1; i <= optionsCount; i++) {
      PollOption option = new PollOption();
      option.setDescription("option" + i);
      options.add(option);
    }
    return pollService.createPoll(poll, options, space.getId(), "message", new Identity(TESTUSER_1), new ArrayList<>(), publicationStartTime);
  }

  private List<Long> optionIds(Poll poll) throws IllegalAccessException {
    return pollService.getPollOptionsByPollId(poll.getId(), new Identity(TESTUSER_1)).stream().map(PollOption::getId).toList();
  }

  /** The options the voter selects on this poll, read from the database, in the order of the poll. */
  private List<Long> selection(Poll poll) throws IllegalAccessException {
    List<Long> voted = pollVoteDAO.findAll()
                                  .stream()
                                  .filter(vote -> vote.getVoterId() == Long.parseLong(user2Identity.getId()))
                                  .map(vote -> vote.getPollOption().getId())
                                  .toList();
    return optionIds(poll).stream().filter(voted::contains).toList();
  }
}
