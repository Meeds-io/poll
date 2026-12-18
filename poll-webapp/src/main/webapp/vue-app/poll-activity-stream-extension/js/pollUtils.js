/*
 * This file is part of the Meeds project (https://meeds.io/).
 * 
 * Copyright (C) 2022 Meeds Association contact@meeds.io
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
export const getRemainingDate = {
  inDays: (t1, t2) => {
    return parseInt((t2-t1)/(24*60*60*1000));
  },

  inHours: (t1, t2) => {
    return parseInt((t2-t1)/(60*60*1000));
  },

  inMinutes: (t1, t2) => {
    return parseInt((t2-t1)/(60*1000));
  }
};

// The shape that the avatar of the platform reads: with every one of these keys present, it asks the server for nothing
export const voterIdentity = voter => ({
  id: voter.id,
  username: voter.username,
  fullname: voter.fullName,
  avatar: voter.avatarUrl,
  enabled: voter.enabled,
  deleted: voter.deleted,
  primaryProperty: null,
  external: null,
});
