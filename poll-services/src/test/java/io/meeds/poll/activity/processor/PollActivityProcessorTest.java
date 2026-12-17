/*
 * This file is part of the Meeds project (https://meeds.io/).
 * Copyright (C) 2026 Meeds Association contact@meeds.io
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
package io.meeds.poll.activity.processor;

import static io.meeds.poll.utils.PollUtils.POLL_ACTIVITY_TYPE;
import static io.meeds.poll.utils.PollUtils.POLL_ID;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Date;
import java.util.HashMap;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import org.exoplatform.commons.utils.CommonsUtils;
import org.exoplatform.services.security.ConversationState;
import org.exoplatform.services.security.Identity;
import org.exoplatform.social.core.activity.model.ExoSocialActivity;
import org.exoplatform.social.core.activity.model.ExoSocialActivityImpl;
import org.exoplatform.social.core.manager.ActivityManager;
import org.exoplatform.social.core.manager.IdentityManager;

import io.meeds.poll.model.Poll;
import io.meeds.poll.model.PollOption;
import io.meeds.poll.rest.model.PollRestEntity;
import io.meeds.poll.service.PollService;

/**
 * Pins that the processed activity carries no data that depends on the viewer.
 * The social layer caches the processed activity once per activity for every
 * viewer, so a vote count or a "voted" flag put there would be served to the
 * next viewer.
 */
@ExtendWith(MockitoExtension.class)
class PollActivityProcessorTest {

  /** The id of the poll the activity references. */
  private static final long POLL_ID_VALUE  = 7L;

  /** The id of the space the poll belongs to. */
  private static final long SPACE_ID       = 3L;

  /** The social identity id of the creator of the poll. */
  private static final long CREATOR_ID     = 11L;

  /** The first option of the poll. */
  private static final long FIRST_OPTION   = 21L;

  /** The second option of the poll. */
  private static final long SECOND_OPTION  = 22L;

  /** The service the poll and its options are read from. */
  @Mock
  private PollService       pollService;

  /** The manager the processor registers itself in; unused by the test. */
  @Mock
  private ActivityManager   activityManager;

  /** The processor under test. */
  @InjectMocks
  private PollActivityProcessor processor;

  @AfterEach
  void clearConversationState() {
    ConversationState.setCurrent(null);
  }

  @Test
  void processedPollCarriesNoVoteData() throws Exception {
    Identity viewer = new Identity("viewer");
    ConversationState.setCurrent(new ConversationState(viewer));
    Poll poll = new Poll();
    poll.setId(POLL_ID_VALUE);
    poll.setQuestion("Lunch?");
    poll.setEndDate(new Date(11508484583260L));
    poll.setCreatorId(CREATOR_ID);
    poll.setSpaceId(SPACE_ID);
    when(pollService.getPollById(POLL_ID_VALUE, viewer)).thenReturn(poll);
    when(pollService.getPollOptionsByPollId(POLL_ID_VALUE, viewer)).thenReturn(List.of(option(FIRST_OPTION, "Pizza"),
                                                                                       option(SECOND_OPTION, "Sushi")));
    ExoSocialActivity activity = new ExoSocialActivityImpl();
    activity.setType("poll");
    activity.setTemplateParams(new HashMap<>(java.util.Map.of(POLL_ID, String.valueOf(POLL_ID_VALUE))));
    IdentityManager identityManager = org.mockito.Mockito.mock(IdentityManager.class);
    org.exoplatform.social.core.identity.model.Identity creator =
                                                               org.mockito.Mockito.mock(org.exoplatform.social.core.identity.model.Identity.class);
    when(creator.getRemoteId()).thenReturn("creator");
    when(identityManager.getIdentity(String.valueOf(CREATOR_ID))).thenReturn(creator);

    try (MockedStatic<CommonsUtils> commonsUtils = mockStatic(CommonsUtils.class)) {
      commonsUtils.when(() -> CommonsUtils.getService(IdentityManager.class)).thenReturn(identityManager);
      processor.processActivity(activity);
    }

    PollRestEntity processed = (PollRestEntity) activity.getLinkedProcessedEntities().get(POLL_ACTIVITY_TYPE);
    assertNotNull(processed);
    assertEquals(POLL_ID_VALUE, processed.getId());
    assertEquals(2, processed.getOptions().size());
    assertEquals("Pizza", processed.getOptions().get(0).getDescription());
    // What is stored in the cache must not hold vote data, whatever the viewer
    verify(pollService, never()).getPollOptionTotalVotes(anyLong(), anyString(), any());
    verify(pollService, never()).isPollOptionVoted(anyLong(), anyString(), any());
    JsonNode json = JsonMapper.builder().build().valueToTree(processed);
    assertFalse(json.has("closed"), "The cached poll must not carry a state computed at read time");
    assertFalse(json.has("resultsVisible"), "The cached poll must not carry the right of a viewer");
    assertFalse(json.has("totalVoters"), "The cached poll must not carry the number of voters");
    for (JsonNode option : json.get("options")) {
      assertFalse(option.has("votes"), "The cached poll must not carry vote counts");
      assertFalse(option.has("voted"), "The cached poll must not carry the viewer's vote");
      assertFalse(option.has("voters"), "The cached poll must not carry who voted");
      assertFalse(option.has("votersCount"), "The cached poll must not carry the number of voters");
    }
  }

  private static PollOption option(long id, String description) {
    PollOption option = new PollOption();
    option.setId(id);
    option.setDescription(description);
    return option;
  }

}
