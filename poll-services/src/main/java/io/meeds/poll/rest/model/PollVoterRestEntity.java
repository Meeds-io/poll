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
package io.meeds.poll.rest.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * What the card needs to draw the avatar of a voter. Never sent for an
 * anonymous poll.
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class PollVoterRestEntity {

  /** The id of the social identity of the voter. */
  private String id;

  private String username;

  private String fullName;

  private String avatarUrl;

  /** Whether the account is enabled: a disabled account shows as such, not with its picture. */
  private boolean enabled;

  /** Whether the account is deleted: social keeps the identity of a deleted account. */
  private boolean deleted;
}
