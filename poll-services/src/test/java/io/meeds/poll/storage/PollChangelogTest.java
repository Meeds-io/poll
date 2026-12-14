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
import static org.junit.jupiter.api.Assertions.assertNull;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;

import org.junit.jupiter.api.Test;

import liquibase.command.CommandScope;
import liquibase.command.core.RollbackCountCommandStep;
import liquibase.command.core.UpdateCountCommandStep;
import liquibase.command.core.helpers.DatabaseChangelogCommandStep;
import liquibase.command.core.helpers.DbUrlConnectionArgumentsCommandStep;
import liquibase.database.Database;
import liquibase.database.DatabaseFactory;
import liquibase.database.jvm.JdbcConnection;

/**
 * Runs the changesets of the eXIP on a database holding a poll created before
 * them: the poll takes the defaults of the new columns, and the changesets roll
 * back.
 */
class PollChangelogTest {

  private static final String CHANGELOG          = "db/changelog/poll-rdbms.db.changelog-master.xml";

  /** The changesets that were there before the eXIP: 1.0.0-0 to 1.0.0-6. */
  private static final int    CHANGESETS_BEFORE  = 6;

  /** The changesets of the eXIP: VOTES_VISIBLE, MULTIPLE_ANSWERS, DURATION_TYPE. */
  private static final int    EXIP_CHANGESETS    = 3;

  private static final String NEW_COLUMNS_FILTER =
                                                 "TABLE_NAME = 'POLL' AND COLUMN_NAME IN ('VOTES_VISIBLE', 'MULTIPLE_ANSWERS', 'DURATION_TYPE')";

  @Test
  void aPollCreatedBeforeTheExipTakesTheDefaultsAndTheChangesetsRollBack() throws Exception {
    try (Connection connection = DriverManager.getConnection("jdbc:hsqldb:mem:pollChangelog;shutdown=true", "SA", "")) {
      Database database = DatabaseFactory.getInstance().findCorrectDatabaseImplementation(new JdbcConnection(connection));
      update(database, CHANGESETS_BEFORE);
      try (Statement statement = connection.createStatement()) {
        statement.executeUpdate("INSERT INTO POLL (QUESTION, CREATOR_ID) VALUES ('Lunch?', 1)");
      }
      // Liquibase turned auto-commit off: the poll is committed before the next changesets
      connection.commit();

      update(database, EXIP_CHANGESETS);

      // The existing poll is anonymous and single choice, with no duration type (R-U1)
      try (Statement statement = connection.createStatement();
          ResultSet poll = statement.executeQuery("SELECT VOTES_VISIBLE, MULTIPLE_ANSWERS, DURATION_TYPE FROM POLL")) {
        poll.next();
        assertFalse(poll.getBoolean("VOTES_VISIBLE"));
        assertFalse(poll.wasNull());
        assertFalse(poll.getBoolean("MULTIPLE_ANSWERS"));
        assertFalse(poll.wasNull());
        assertNull(poll.getString("DURATION_TYPE"));
      }
      assertEquals(EXIP_CHANGESETS, countNewColumns(connection));

      rollback(database, EXIP_CHANGESETS);

      assertEquals(0, countNewColumns(connection));
      // The poll is still there
      try (Statement statement = connection.createStatement();
          ResultSet count = statement.executeQuery("SELECT COUNT(*) FROM POLL")) {
        count.next();
        assertEquals(1, count.getInt(1));
      }
    }
  }

  private static void update(Database database, int count) throws Exception {
    new CommandScope(UpdateCountCommandStep.COMMAND_NAME).addArgumentValue(DbUrlConnectionArgumentsCommandStep.DATABASE_ARG,
                                                                           database)
                                                         .addArgumentValue(UpdateCountCommandStep.CHANGELOG_FILE_ARG, CHANGELOG)
                                                         .addArgumentValue(UpdateCountCommandStep.COUNT_ARG, count)
                                                         .execute();
  }

  private static void rollback(Database database, int count) throws Exception {
    new CommandScope(RollbackCountCommandStep.COMMAND_NAME).addArgumentValue(DbUrlConnectionArgumentsCommandStep.DATABASE_ARG,
                                                                             database)
                                                           .addArgumentValue(DatabaseChangelogCommandStep.CHANGELOG_FILE_ARG, CHANGELOG)
                                                           .addArgumentValue(RollbackCountCommandStep.COUNT_ARG, count)
                                                           .execute();
  }

  private static int countNewColumns(Connection connection) throws Exception {
    try (Statement statement = connection.createStatement();
        ResultSet count = statement.executeQuery("SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS WHERE " + NEW_COLUMNS_FILTER)) {
      count.next();
      return count.getInt(1);
    }
  }
}
