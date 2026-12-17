<!--
  This file is part of the Meeds project (https://meeds.io/).

  Copyright (C) 2026 Meeds Association contact@meeds.io

  This program is free software; you can redistribute it and/or
  modify it under the terms of the GNU Lesser General Public
  License as published by the Free Software Foundation; either
  version 3 of the License, or (at your option) any later version.
  This program is distributed in the hope that it will be useful,
  but WITHOUT ANY WARRANTY; without even the implied warranty of
  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the GNU
  Lesser General Public License for more details.

  You should have received a copy of the GNU Lesser General Public License
  along with this program; if not, write to the Free Software Foundation,
  Inc., 51 Franklin Street, Fifth Floor, Boston, MA  02110-1301, USA.
-->
<template>
  <!-- One drawer for the whole page, mounted by main.js: it opens on the event of the voters of a card -->
  <exo-drawer
    ref="pollVotesDrawer"
    id="pollVotesDrawer"
    :right="!$vuetify.rtl"
    disable-pull-to-refresh>
    <template slot="title">
      <span class="pollVotesDrawerTitle" v-text="$t('activity.poll.votesDrawer.title')"></span>
    </template>
    <template slot="content">
      <div class="pollVotesDrawerContent"></div>
    </template>
  </exo-drawer>
</template>
<script>
export default {
  created() {
    document.addEventListener('poll-votes-drawer-open', this.open);
  },
  beforeDestroy() {
    document.removeEventListener('poll-votes-drawer-open', this.open);
  },
  methods: {
    open() {
      this.$refs.pollVotesDrawer.open();
    },
  },
};
</script>
