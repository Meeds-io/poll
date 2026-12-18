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
package io.meeds.poll.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class OffsetPageRequestTest {

  @Test
  void hasPreviousFollowsTheOffsetNotTheFixedPageNumber() {
    assertFalse(new OffsetPageRequest(0, 10).hasPrevious());
    assertTrue(new OffsetPageRequest(5, 10).hasPrevious());
    assertTrue(new OffsetPageRequest(20, 10).hasPrevious());
  }

  @Test
  void previousOrFirstGoesBackFromTheOffset() {
    assertEquals(10, new OffsetPageRequest(20, 10).previousOrFirst().getOffset());
    assertEquals(0, new OffsetPageRequest(5, 10).previousOrFirst().getOffset());
    assertEquals(0, new OffsetPageRequest(0, 10).previousOrFirst().getOffset());
  }
}
