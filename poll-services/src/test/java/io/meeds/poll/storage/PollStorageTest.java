/**
 * This file is part of the Meeds project (https://meeds.io/).
 *
 * Copyright (C) 2020 - 2023 Meeds Association contact@meeds.io
 *
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU Lesser General Public
 * License as published by the Free Software Foundation; either
 * version 3 of the License, or (at your option) any later version.
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * Lesser General Public License for more details.
 * You should have received a copy of the GNU Lesser General Public License
 * along with this program; if not, write to the Free Software Foundation,
 * Inc., 51 Franklin Street, Fifth Floor, Boston, MA 02110-1301, USA.
 */
package io.meeds.poll.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.junit.jupiter.SpringExtension;

import io.meeds.kernel.test.KernelExtension;
import io.meeds.poll.BasePollTest;
import io.meeds.poll.dao.PollDAO;
import io.meeds.poll.dao.PollOptionDAO;
import io.meeds.poll.dao.PollVoteDAO;
import io.meeds.poll.entity.PollEntity;
import io.meeds.poll.entity.PollOptionEntity;
import io.meeds.poll.entity.PollVoteEntity;
import io.meeds.poll.model.Poll;
import io.meeds.poll.model.PollOption;
import io.meeds.poll.model.PollVote;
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
public class PollStorageTest extends BasePollTest { // NOSONAR

  private static final long STORED_POLL_CREATOR_ID = 653L;

  private static final long STORED_VOTER_ID        = 225L;

  @Autowired
  private PollStorage       pollStorage;

  @Autowired
  private PollDAO           pollDAO;

  @Autowired
  private PollOptionDAO     pollOptionDAO;

  @Autowired
  private PollVoteDAO       pollVoteDAO;

  @AfterEach
  public void teardown() {
    pollVoteDAO.deleteAll();
    pollOptionDAO.deleteAll();
    pollDAO.deleteAll();
  }

  @Test
  public void createPoll() throws Exception { // NOSONAR
    // Given
    Poll poll = createPollInstance();
    PollOption pollOption = createPollOptionInstance(poll);

    // When
    Poll createdPoll = pollStorage.createPoll(poll, Collections.singletonList(pollOption));

    // Then
    assertNotNull(createdPoll);
    assertEquals(poll.getQuestion(), createdPoll.getQuestion());
    assertEquals(poll.getCreatedDate(), createdPoll.getCreatedDate());
    assertEquals(poll.getEndDate(), createdPoll.getEndDate());
    assertEquals(poll.getCreatorId(), createdPoll.getCreatorId());
  }

  @Test
  public void getPollById() throws Exception { // NOSONAR
    // Given
    PollEntity pollEntity = createPollEntity();

    // When
    Poll poll = pollStorage.getPollById(pollEntity.getId());

    // Then
    assertNotNull(poll);
    assertEquals(pollEntity.getId().longValue(), poll.getId());
    assertEquals(pollEntity.getQuestion(), poll.getQuestion());
    assertEquals(pollEntity.getCreatedDate(), poll.getCreatedDate());
    assertEquals(pollEntity.getEndDate(), poll.getEndDate());
    assertEquals(pollEntity.getCreatorId(), poll.getCreatorId());
  }

  @Test
  public void getPollOptionsByPollId() throws Exception { // NOSONAR
    PollEntity pollEntity = createPollEntity();
    PollOptionEntity pollOptionEntity = createPollOptionEntity(pollEntity);

    List<PollOption> retrievedPollOptions = pollStorage.getPollOptionsByPollId(pollEntity.getId());

    assertNotNull(retrievedPollOptions);
    assertEquals((long) pollOptionEntity.getId(), retrievedPollOptions.get(0).getId());
    assertEquals(pollOptionEntity.getDescription(), retrievedPollOptions.get(0).getDescription());
  }

  @Test
  public void updatePoll() throws Exception { // NOSONAR
    PollEntity pollEntity = createPollEntity();

    Poll poll = pollStorage.getPollById(pollEntity.getId());
    poll.setActivityId(55468l);

    Poll updatedPoll = pollStorage.updatePoll(poll);

    assertNotNull(updatedPoll);
    assertEquals(poll.getActivityId(), updatedPoll.getActivityId());

    updatedPoll = pollStorage.getPollById(pollEntity.getId());
    assertEquals(poll.getActivityId(), updatedPoll.getActivityId());
  }

  @Test
  public void createPollVote() throws Exception { // NOSONAR
    PollEntity pollEntity = createPollEntity();
    PollOptionEntity pollOptionEntity = createPollOptionEntity(pollEntity);
    PollVote pollVote = createPollVoteInstance(pollOptionEntity.getId());

    PollVote createdPollVote = pollStorage.createPollVote(pollVote);

    assertNotNull(createdPollVote);
    assertEquals(pollVote.getVoterId(), createdPollVote.getVoterId());
    assertEquals(pollVote.getPollOptionId(), createdPollVote.getPollOptionId());
  }

  @Test
  public void countPollOptionTotalVotes() throws Exception { // NOSONAR
    PollEntity pollEntity = createPollEntity();
    PollOptionEntity pollOptionEntity = createPollOptionEntity(pollEntity);

    assertEquals(0, pollStorage.countPollOptionTotalVotes(pollOptionEntity.getId()));

    pollStorage.createPollVote(new PollVote(pollOptionEntity.getId(), 1l, new Date()));
    assertEquals(1, pollStorage.countPollOptionTotalVotes(pollOptionEntity.getId()));

    assertThrows(Exception.class, () -> pollStorage.createPollVote(new PollVote(pollOptionEntity.getId(), 1l, new Date())));
    assertEquals(1, pollStorage.countPollOptionTotalVotes(pollOptionEntity.getId()));

    pollStorage.createPollVote(new PollVote(pollOptionEntity.getId(), 2l, new Date()));
    assertEquals(2, pollStorage.countPollOptionTotalVotes(pollOptionEntity.getId()));
  }

  @Test
  public void countPollOptionTotalVotesByUser() throws Exception { // NOSONAR
    PollEntity pollEntity = createPollEntity();
    PollOptionEntity pollOptionEntity = createPollOptionEntity(pollEntity);

    assertEquals(0, pollStorage.countPollOptionTotalVotesByUser(pollOptionEntity.getId(), 1l));
    assertEquals(0, pollStorage.countPollOptionTotalVotesByUser(pollOptionEntity.getId(), 2l));

    pollStorage.createPollVote(new PollVote(pollOptionEntity.getId(), 1l, new Date()));
    assertEquals(1, pollStorage.countPollOptionTotalVotesByUser(pollOptionEntity.getId(), 1l));
    assertEquals(0, pollStorage.countPollOptionTotalVotesByUser(pollOptionEntity.getId(), 2l));

    assertThrows(Exception.class, () -> pollStorage.createPollVote(new PollVote(pollOptionEntity.getId(), 1l, new Date())));
    assertEquals(1, pollStorage.countPollOptionTotalVotesByUser(pollOptionEntity.getId(), 1l));
    assertEquals(0, pollStorage.countPollOptionTotalVotesByUser(pollOptionEntity.getId(), 2l));

    pollStorage.createPollVote(new PollVote(pollOptionEntity.getId(), 2l, new Date()));
    assertEquals(1, pollStorage.countPollOptionTotalVotesByUser(pollOptionEntity.getId(), 1l));
    assertEquals(1, pollStorage.countPollOptionTotalVotesByUser(pollOptionEntity.getId(), 2l));
  }

  @Test
  public void getPollOptionById() throws Exception { // NOSONAR
    PollEntity pollEntity = createPollEntity();
    PollOptionEntity pollOptionEntity = createPollOptionEntity(pollEntity);

    // When
    PollOption retrievedPollOption = pollStorage.getPollOptionById(pollOptionEntity.getId());

    // Then
    assertNotNull(retrievedPollOption);
    assertEquals((long) pollOptionEntity.getId(), retrievedPollOption.getId());
    assertEquals((long) pollEntity.getId(), retrievedPollOption.getPollId());
    assertEquals(pollOptionEntity.getDescription(), retrievedPollOption.getDescription());
  }

  @Test
  public void countPollOptionsByPollId() throws Exception { // NOSONAR
    PollEntity pollEntity = createPollEntity();

    createPollOptionEntity(pollEntity);
    assertEquals(1, pollStorage.countPollOptionsByPollId(pollEntity.getId()));

    createPollOptionEntity(pollEntity);
    assertEquals(2, pollStorage.countPollOptionsByPollId(pollEntity.getId()));
  }

  @Test
  public void countPollTotalVotes() throws Exception { // NOSONAR
    // NOSONAR
    PollEntity pollEntity = createPollEntity();
    PollOptionEntity pollOptionEntity = createPollOptionEntity(pollEntity);

    assertEquals(0, pollStorage.countPollTotalVotes(pollEntity.getId()));

    pollStorage.createPollVote(new PollVote(pollOptionEntity.getId(), 1l, new Date()));
    assertEquals(1, pollStorage.countPollTotalVotes(pollEntity.getId()));

    assertThrows(Exception.class, () -> pollStorage.createPollVote(new PollVote(pollOptionEntity.getId(), 1l, new Date())));
    assertEquals(1, pollStorage.countPollTotalVotes(pollEntity.getId()));

    pollStorage.createPollVote(new PollVote(pollOptionEntity.getId(), 2l, new Date()));
    assertEquals(2, pollStorage.countPollTotalVotes(pollEntity.getId()));
  }

  @Test
  public void didVote() throws Exception { // NOSONAR
    // Given
    PollEntity pollEntity = createPollEntity();
    PollOptionEntity pollOptionEntity = createPollOptionEntity(pollEntity);

    boolean didVote = pollStorage.didVote(STORED_VOTER_ID, pollEntity.getId());
    assertFalse(didVote);

    createPollVoteEntity(pollOptionEntity);
    didVote = pollStorage.didVote(STORED_VOTER_ID, pollEntity.getId());
    assertTrue(didVote);
  }

  protected Poll createPollInstance() {
    Date createdDate = new Date(System.currentTimeMillis());
    Date endDate = new Date(11508484583260L);
    Poll poll = new Poll();
    poll.setQuestion("q1");
    poll.setCreatedDate(createdDate);
    poll.setEndDate(endDate);
    poll.setCreatorId(1L);
    return poll;
  }

  protected PollOption createPollOptionInstance(Poll poll) {
    PollOption pollOption = new PollOption();
    pollOption.setPollId(poll.getId());
    pollOption.setDescription("pollOption description");
    return pollOption;
  }

  protected PollVote createPollVoteInstance(long optionId) {
    PollVote pollVote = new PollVote();
    pollVote.setVoteDate(new Date());
    pollVote.setPollOptionId(optionId);
    pollVote.setVoterId(8554L);
    return pollVote;
  }

  @Test
  public void aVoterIsCountedOnceWhateverTheNumberOfOptionsTheyChose() throws Exception { // NOSONAR
    PollEntity pollEntity = createPollEntity();
    PollOptionEntity first = createPollOptionEntity(pollEntity);
    PollOptionEntity second = createPollOptionEntity(pollEntity);
    PollOptionEntity third = createPollOptionEntity(pollEntity);
    // One voter on two options, another on one, nobody on the third
    createPollVoteEntity(first, STORED_VOTER_ID);
    createPollVoteEntity(second, STORED_VOTER_ID);
    createPollVoteEntity(first, STORED_VOTER_ID + 1);
    // The votes of another poll are not counted
    PollOptionEntity otherPollOption = createPollOptionEntity(createPollEntity());
    createPollVoteEntity(otherPollOption, STORED_VOTER_ID + 2);

    assertEquals(2, pollStorage.countPollVoters(pollEntity.getId()));
    assertEquals(0, pollStorage.countPollVoters(createPollEntity().getId()));
    assertEquals(3, pollStorage.countPollTotalVotes(pollEntity.getId()), "the votes are still counted per option chosen");
    assertEquals(0, pollVoteDAO.countByPollOptionId(third.getId()));
  }

  @Test
  public void theVotesOfAPollAreCountedPerOptionInOneQuery() throws Exception { // NOSONAR
    PollEntity pollEntity = createPollEntity();
    PollOptionEntity first = createPollOptionEntity(pollEntity);
    PollOptionEntity second = createPollOptionEntity(pollEntity);
    PollOptionEntity third = createPollOptionEntity(pollEntity);
    createPollVoteEntity(first, STORED_VOTER_ID);
    createPollVoteEntity(second, STORED_VOTER_ID);
    createPollVoteEntity(first, STORED_VOTER_ID + 1);
    PollOptionEntity otherPollOption = createPollOptionEntity(createPollEntity());
    createPollVoteEntity(otherPollOption, STORED_VOTER_ID + 2);

    Map<Long, Integer> votes = pollStorage.countPollVotesByOption(pollEntity.getId());

    assertEquals(2, votes.get(first.getId()));
    assertEquals(1, votes.get(second.getId()));
    // An option nobody chose is not in the answer: the caller reads it as no vote
    assertFalse(votes.containsKey(third.getId()));
    assertFalse(votes.containsKey(otherPollOption.getId()));
    assertEquals(2, votes.size());
  }

  @Test
  public void theMostRecentVotersOfAnOptionComeFirstAndAreLimited() throws Exception { // NOSONAR
    PollEntity pollEntity = createPollEntity();
    PollOptionEntity option = createPollOptionEntity(pollEntity);
    long now = System.currentTimeMillis();
    // Voted in this order of time: 4 (now + 3 s), 2 (now + 2 s), 3 (now + 1 s), 1 (now), 5 (now, same instant as 1)
    createPollVoteEntity(option, STORED_VOTER_ID + 1, new Date(now));
    createPollVoteEntity(option, STORED_VOTER_ID + 2, new Date(now + 2000));
    createPollVoteEntity(option, STORED_VOTER_ID + 3, new Date(now + 1000));
    createPollVoteEntity(option, STORED_VOTER_ID + 4, new Date(now + 3000));
    createPollVoteEntity(option, STORED_VOTER_ID + 5, new Date(now));
    // Neither another option of the poll nor another poll is mixed in, even when more recent
    createPollVoteEntity(createPollOptionEntity(pollEntity), STORED_VOTER_ID + 6, new Date(now + 9000));
    createPollVoteEntity(createPollOptionEntity(createPollEntity()), STORED_VOTER_ID + 7, new Date(now + 9000));

    assertEquals(List.of(STORED_VOTER_ID + 4, STORED_VOTER_ID + 2, STORED_VOTER_ID + 3),
                 pollStorage.getMostRecentVoterIds(option.getId(), 3));
    // Two votes at the same instant: the one saved last comes first, so the order never changes between two reads
    assertEquals(List.of(STORED_VOTER_ID + 4, STORED_VOTER_ID + 2, STORED_VOTER_ID + 3, STORED_VOTER_ID + 5, STORED_VOTER_ID + 1),
                 pollStorage.getMostRecentVoterIds(option.getId(), 10));
    assertTrue(pollStorage.getMostRecentVoterIds(createPollOptionEntity(pollEntity).getId(), 3).isEmpty());
  }

  @Test
  public void aPageOfTheVotersOfAnOptionStartsWhereTheOffsetSays() throws Exception { // NOSONAR
    PollEntity pollEntity = createPollEntity();
    PollOptionEntity option = createPollOptionEntity(pollEntity);
    long now = System.currentTimeMillis();
    // Five voters, the most recent first: +5, +4, +3, +2, +1
    for (int i = 1; i <= 5; i++) {
      createPollVoteEntity(option, STORED_VOTER_ID + i, new Date(now + i * 1000L));
    }

    assertEquals(List.of(STORED_VOTER_ID + 5, STORED_VOTER_ID + 4), pollStorage.getMostRecentVoterIds(option.getId(), 0, 2));
    // An offset that is not a multiple of the size: the page starts at the third voter
    assertEquals(List.of(STORED_VOTER_ID + 3, STORED_VOTER_ID + 2, STORED_VOTER_ID + 1),
                 pollStorage.getMostRecentVoterIds(option.getId(), 2, 3));
    assertEquals(List.of(STORED_VOTER_ID + 2, STORED_VOTER_ID + 1), pollStorage.getMostRecentVoterIds(option.getId(), 3, 10));
    assertTrue(pollStorage.getMostRecentVoterIds(option.getId(), 5, 10).isEmpty());
  }

  protected PollEntity createPollEntity() {
    Date createdDate = new Date(System.currentTimeMillis());
    Date endDate = new Date(11508484583260L);
    PollEntity pollEntity = new PollEntity();
    pollEntity.setQuestion("q" + System.currentTimeMillis());
    pollEntity.setCreatedDate(createdDate);
    pollEntity.setEndDate(endDate);
    pollEntity.setCreatorId(STORED_POLL_CREATOR_ID);
    return pollDAO.save(pollEntity);
  }

  protected PollOptionEntity createPollOptionEntity(PollEntity pollEntity) {
    PollOptionEntity pollOptionEntity = new PollOptionEntity();
    pollOptionEntity.setPoll(pollEntity);
    pollOptionEntity.setDescription("pollOption description");
    return pollOptionDAO.save(pollOptionEntity);
  }

  protected PollVoteEntity createPollVoteEntity(PollOptionEntity pollOptionEntity) {
    return createPollVoteEntity(pollOptionEntity, STORED_VOTER_ID);
  }

  protected PollVoteEntity createPollVoteEntity(PollOptionEntity pollOptionEntity, long voterId) {
    return createPollVoteEntity(pollOptionEntity, voterId, new Date(System.currentTimeMillis()));
  }

  protected PollVoteEntity createPollVoteEntity(PollOptionEntity pollOptionEntity, long voterId, Date voteDate) {
    PollVoteEntity pollVoteEntity = new PollVoteEntity();
    pollVoteEntity.setPollOption(pollOptionEntity);
    pollVoteEntity.setVoterId(voterId);
    pollVoteEntity.setVoteDate(voteDate);
    return pollVoteDAO.save(pollVoteEntity);
  }

}
