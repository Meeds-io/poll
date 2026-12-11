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

import static io.meeds.poll.utils.PollUtils.CUSTOM_DURATION;
import static io.meeds.poll.utils.PollUtils.POLL_ACTIVITY_TYPE;
import static io.meeds.poll.utils.PollUtils.POLL_ID;

import java.util.Map;

import jakarta.annotation.PostConstruct;

import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import org.exoplatform.container.xml.InitParams;
import org.exoplatform.container.xml.ValueParam;
import org.exoplatform.services.security.Identity;
import org.exoplatform.social.core.ActivityTypePlugin;
import org.exoplatform.social.core.activity.model.ExoSocialActivity;
import org.exoplatform.social.core.manager.ActivityManager;

import io.meeds.poll.service.PollService;

/**
 * Makes the scheduled post of a poll with a custom end date not editable until
 * its publication: the post could otherwise be rescheduled after the end date
 * of its poll. Social then refuses, for that post, "Edit", "Publish now"
 * ({@code PUT /activities/{id}/publish}), the activity update
 * ({@code PUT /activities/{id}}), attachment changes and the EVA tools
 * update_activity and publish_scheduled_activity_now; cancelling the post
 * still works. Any other case is left to the default rule of social.
 */
@Component
public class PollActivityTypePlugin extends ActivityTypePlugin {

  @Autowired
  private ActivityManager activityManager;

  @Autowired
  private PollService     pollService;

  public PollActivityTypePlugin() {
    super(initParams());
  }

  @PostConstruct
  public void init() {
    activityManager.addActivityTypePlugin(this);
  }

  /**
   * @return false for the scheduled post of a custom end date poll
   * @throws UnsupportedOperationException in any other case, so that social
   *           applies its default rule
   */
  @Override
  public boolean isActivityEditable(ExoSocialActivity activity, Identity identity) {
    Long publicationStartTime = activity.getPublicationStartTime();
    Map<String, String> templateParams = activity.getTemplateParams();
    // Same test as social for a scheduled post
    if (publicationStartTime != null && publicationStartTime > 0 && templateParams != null
        && StringUtils.isNumeric(templateParams.get(POLL_ID))) {
      try {
        // Read without the rights of the user: this rule only refuses, also to an author who left the space
        if (CUSTOM_DURATION.equals(pollService.getPollDurationType(Long.parseLong(templateParams.get(POLL_ID))))) {
          return false;
        }
      } catch (NumberFormatException e) {
        // Too long for a poll id: social only catches the exception of the default rule
      }
    }
    throw new UnsupportedOperationException();
  }

  private static InitParams initParams() {
    InitParams params = new InitParams();
    params.addParameter(valueParam(ACTIVITY_TYPE_PARAM, POLL_ACTIVITY_TYPE));
    // Social reads it for every type that has a plugin
    params.addParameter(valueParam(ENABLE_NOTIFICATION_PARAM, "true"));
    return params;
  }

  private static ValueParam valueParam(String name, String value) {
    ValueParam param = new ValueParam();
    param.setName(name);
    param.setValue(value);
    return param;
  }

}
