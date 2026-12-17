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
package io.meeds.poll.model;

import java.util.List;

import org.exoplatform.social.core.identity.model.Identity;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * An option of a poll as seen by one user. A null value means that the data is
 * not visible to this user.
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class PollOptionView {

  private long    id;

  private String  description;

  /** Whether this user voted for the option. */
  private Boolean voted;

  /** The number of votes of the option. */
  private Integer votes;

  /**
   * The most recent voters of the option, at most three, the most recent
   * vote first. Null unless the poll shows who voted and this user sees the
   * results: an anonymous poll never has them.
   */
  private List<Identity> voters;

  /** The number of voters of the option, set with {@link #voters}. */
  private Integer votersCount;
}
