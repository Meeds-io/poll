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
package io.meeds.poll.dao;

import java.util.Date;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import io.meeds.poll.entity.PollEntity;

public interface PollDAO extends JpaRepository<PollEntity, Long> {

  /**
   * Sets the dates of a poll only when it was posted with the given activity
   * and its end date is still within the given bounds, in one statement.
   *
   * @return the number of updated polls: 0 or 1
   */
  @Modifying(flushAutomatically = true, clearAutomatically = true)
  @Query("""
      UPDATE Poll p SET p.createdDate = :createdDate, p.endDate = :endDate
      WHERE p.id = :pollId AND p.activityId = :activityId
        AND p.endDate BETWEEN :expectedEndMin AND :expectedEndMax
      """)
  int updateDatesIfUnchanged(@Param("pollId") long pollId,
                             @Param("activityId") long activityId,
                             @Param("createdDate") Date createdDate,
                             @Param("endDate") Date endDate,
                             @Param("expectedEndMin") Date expectedEndMin,
                             @Param("expectedEndMax") Date expectedEndMax);
}
