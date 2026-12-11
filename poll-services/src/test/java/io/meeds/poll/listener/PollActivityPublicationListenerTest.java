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
package io.meeds.poll.listener;

import static io.meeds.poll.utils.PollUtils.POLL_ACTIVITY_TYPE;
import static io.meeds.poll.utils.PollUtils.POLL_ID;
import static io.meeds.poll.utils.PollUtils.POLL_PUBLICATION_DURATION;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.any;

import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.exoplatform.social.core.activity.ActivityLifeCycleEvent;
import org.exoplatform.social.core.activity.model.ExoSocialActivity;
import org.exoplatform.social.core.activity.model.ExoSocialActivityImpl;
import org.exoplatform.social.core.manager.ActivityManager;

import io.meeds.poll.service.PollService;

/**
 * The listener only hands the publication to the service, which checks that
 * the activity is the one of the poll and that the dates are untouched (see
 * PollServiceTest).
 */
@ExtendWith(MockitoExtension.class)
class PollActivityPublicationListenerTest {

  /** The id of the poll the activities reference. */
  private static final long               POLL_ID_VALUE = 7L;

  /** The id of the published activity. */
  private static final long               ACTIVITY_ID   = 99L;

  /** The chosen duration of the poll, in milliseconds. */
  private static final long               DURATION      = 3_600_000L;

  /** The effective publication time, with milliseconds. */
  private static final long               POSTED_TIME   = 1_800_000_000_123L;

  /** The activity manager the listener updates the activity with. */
  @Mock
  private ActivityManager                 activityManager;

  /** The service the publication dates are applied by. */
  @Mock
  private PollService                     pollService;

  /** The creation event handed to the listener. */
  @Mock
  private ActivityLifeCycleEvent          event;

  /** The tested listener. */
  @InjectMocks
  private PollActivityPublicationListener listener;

  /**
   * The published activity hands its posted time to the service, then its
   * duration param is blanked, whether the dates moved or not.
   */
  @Test
  void publishedActivityAppliesItsPostedTimeAndBlanksItsDuration() {
    for (boolean applied : new boolean[] { true, false }) {
      clearInvocations(activityManager);
      ExoSocialActivity activity = activity(String.valueOf(ACTIVITY_ID));
      when(event.getActivity()).thenReturn(activity);
      when(pollService.applyPublicationDates(POLL_ID_VALUE, ACTIVITY_ID, POSTED_TIME, DURATION)).thenReturn(applied);

      listener.saveActivity(event);

      assertEquals("", activity.getTemplateParams().get(POLL_PUBLICATION_DURATION), "applied " + applied);
      verify(activityManager).updateActivity(activity, false);
    }
  }

  /**
   * An activity whose id is not a number cannot be the activity of a poll:
   * nothing is applied nor updated.
   */
  @Test
  void activityWithoutNumericIdUpdatesNothing() {
    for (String id : new String[] { null, "", "abc", "99a" }) {
      when(event.getActivity()).thenReturn(activity(id));

      listener.saveActivity(event);
    }
    verifyNoInteractions(pollService);
    verify(activityManager, never()).updateActivity(any(), anyBoolean());
  }

  /**
   * An activity without duration param is not a scheduled poll being
   * published: it is ignored.
   */
  @Test
  void activityWithoutDurationIsIgnored() {
    ExoSocialActivity activity = activity(String.valueOf(ACTIVITY_ID));
    activity.getTemplateParams().put(POLL_PUBLICATION_DURATION, "");
    when(event.getActivity()).thenReturn(activity);

    listener.saveActivity(event);

    verify(pollService, never()).applyPublicationDates(anyLong(), anyLong(), anyLong(), anyLong());
    verify(activityManager, never()).updateActivity(any(), anyBoolean());
  }

  /**
   * @param id the id of the activity
   * @return a published scheduled poll activity referencing the poll
   */
  private static ExoSocialActivity activity(String id) {
    ExoSocialActivity activity = new ExoSocialActivityImpl();
    activity.setId(id);
    activity.setType(POLL_ACTIVITY_TYPE);
    activity.setPostedTime(POSTED_TIME);
    Map<String, String> params = new HashMap<>();
    params.put(POLL_ID, String.valueOf(POLL_ID_VALUE));
    params.put(POLL_PUBLICATION_DURATION, String.valueOf(DURATION));
    activity.setTemplateParams(params);
    return activity;
  }

}
