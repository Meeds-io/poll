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
package io.meeds.poll.activity.plugin;

import static io.meeds.poll.utils.PollUtils.POLL_ACTIVITY_TYPE;
import static io.meeds.poll.utils.PollUtils.POLL_ID;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.exoplatform.services.security.Identity;
import org.exoplatform.social.core.activity.model.ExoSocialActivity;
import org.exoplatform.social.core.activity.model.ExoSocialActivityImpl;
import org.exoplatform.social.core.manager.ActivityManager;

import io.meeds.poll.service.PollService;

@ExtendWith(MockitoExtension.class)
class PollActivityTypePluginTest {

  private static final long        POLL_ID_VALUE = 7L;

  private static final Identity    USER          = new Identity("john");

  @Mock
  private ActivityManager          activityManager;

  @Mock
  private PollService              pollService;

  @InjectMocks
  private PollActivityTypePlugin   plugin;

  @Test
  void registersItselfForPollActivitiesWithNotifications() {
    plugin.init();

    verify(activityManager).addActivityTypePlugin(plugin);
    assertEquals(POLL_ACTIVITY_TYPE, plugin.getActivityType());
    assertTrue(plugin.isEnableNotification());
  }

  @Test
  void scheduledPostOfACustomDatePollIsNotEditable() {
    // Read without the rights of the user: the author who left the space is refused too
    when(pollService.getPollDurationType(POLL_ID_VALUE)).thenReturn("custom");

    assertFalse(plugin.isActivityEditable(activity(String.valueOf(POLL_ID_VALUE), System.currentTimeMillis() + 3600000L), USER));
  }

  @Test
  void scheduledPostOfARelativeDurationPollKeepsTheDefaultRule() {
    when(pollService.getPollDurationType(POLL_ID_VALUE)).thenReturn("1day");
    ExoSocialActivity activity = activity(String.valueOf(POLL_ID_VALUE), System.currentTimeMillis() + 3600000L);

    assertThrows(UnsupportedOperationException.class, () -> plugin.isActivityEditable(activity, USER));
  }

  @Test
  void publishedPostKeepsTheDefaultRule() {
    for (Long publicationStartTime : new Long[] { null, 0L }) {
      ExoSocialActivity activity = activity(String.valueOf(POLL_ID_VALUE), publicationStartTime);

      assertThrows(UnsupportedOperationException.class, () -> plugin.isActivityEditable(activity, USER));
    }
  }

  @Test
  void unknownPollKeepsTheDefaultRule() {
    when(pollService.getPollDurationType(POLL_ID_VALUE)).thenReturn(null);
    long scheduled = System.currentTimeMillis() + 3600000L;

    // A poll id too long for a long must not break the post: social only catches the default rule exception
    for (String pollId : new String[] { null, "abc", "99999999999999999999", String.valueOf(POLL_ID_VALUE) }) {
      ExoSocialActivity activity = activity(pollId, scheduled);
      assertThrows(UnsupportedOperationException.class, () -> plugin.isActivityEditable(activity, USER), "poll id " + pollId);
    }
  }

  private static ExoSocialActivity activity(String pollId, Long publicationStartTime) {
    ExoSocialActivity activity = new ExoSocialActivityImpl();
    activity.setType(POLL_ACTIVITY_TYPE);
    activity.setPublicationStartTime(publicationStartTime);
    Map<String, String> params = new HashMap<>();
    if (pollId != null) {
      params.put(POLL_ID, pollId);
    }
    activity.setTemplateParams(params);
    return activity;
  }

}
