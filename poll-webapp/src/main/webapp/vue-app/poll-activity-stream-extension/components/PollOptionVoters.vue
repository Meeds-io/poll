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
  <!-- One focusable button for the whole group: the click is captured, so that no avatar follows its profile link -->
  <div
    :aria-label="$t('activity.poll.voters.ariaLabel', {0: optionName})"
    class="poll-option-voters d-flex align-center"
    role="button"
    tabindex="0"
    @mouseenter="seeAllShown = true"
    @mouseleave="seeAllShown = false"
    @focusin="seeAllShown = true"
    @focusout="seeAllShown = false"
    @click.capture.stop.prevent="openVotes"
    @keydown.enter.space.prevent.stop="openVotes">
    <!-- The avatars are only for the eyes: the group is the button above. They stay mounted under "See All": mounting them again would read each user again -->
    <div
      v-show="!seeAllShown"
      class="poll-option-voters-avatars"
      aria-hidden="true"
      inert>
      <exo-user-avatars-list
        :users="users"
        :default-length="votersCount"
        :max="maxVoters"
        :icon-size="24"
        :popover="false"
        margin-left="ml-n3"
        compact />
    </div>
    <span
      v-show="seeAllShown"
      class="poll-option-voters-see-all text-subtitle-font-size primary--text font-weight-bold text-no-wrap"
      v-text="$t('activity.poll.voters.seeAll')"></span>
  </div>
</template>
<script>
export default {
  props: {
    pollId: {
      type: Number,
      default: null,
    },
    optionName: {
      type: String,
      default: '',
    },
    voters: {
      type: Array,
      default: () => [],
    },
    votersCount: {
      type: Number,
      default: 0,
    },
  },
  data: () => ({
    seeAllShown: false,
    maxVoters: 3,
  }),
  computed: {
    users() {
      // The shape that the avatar of the platform reads: with every one of these keys present, it asks the server for nothing
      return this.voters.map(voter => ({
        id: voter.id,
        username: voter.username,
        fullname: voter.fullName,
        avatar: voter.avatarUrl,
        enabled: voter.enabled,
        deleted: voter.deleted,
        primaryProperty: null,
        external: null,
      }));
    },
  },
  methods: {
    openVotes() {
      // The drawer of the votes is another story: it listens to this event
      document.dispatchEvent(new CustomEvent('poll-votes-drawer-open', {detail: {pollId: this.pollId}}));
    },
  },
};
</script>
