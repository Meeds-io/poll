<!--
This file is part of the Meeds project (https://meeds.io/).
 
Copyright (C) 2022 Meeds Association contact@meeds.io
 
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
  <div id="poll-activity-stream" v-if="poll">
    <v-card
      :loading="loading"
      class="border-color card-border-radius my-3 pa-5"
      outlined>
      <poll-activity
        v-if="!loading"
        :poll="poll"
        :is-space-member="isSpaceMember"
        :scheduled="scheduled"
        @submit-vote="submitVote" />
    </v-card>
    <div
      class="votes-remaining-state text-subtitle"
      v-text="remainingTime">
    </div>
  </div>
</template>

<script>

export default {
  props: {
    activity: {
      type: Object,
      default: null,
    },
  },
  data: () => ({
    poll: null,
    loading: false,
    // The poll as the server last answered, kept apart from the card, which shows the click before the answer
    storedPoll: null,
    // The selection of the last click while a request is on its way: sent when that request returns
    queuedSelection: null,
    sending: false,
  }),
  computed: {
    remainingTime() {
      const nowDateTime = new Date().getTime();
      const endDateTime = this.poll && this.poll.endDateTime;
      const days = this.$pollUtils.getRemainingDate.inDays(nowDateTime, endDateTime);
      const hours = this.$pollUtils.getRemainingDate.inHours(nowDateTime, endDateTime) - this.$pollUtils.getRemainingDate.inDays(nowDateTime, endDateTime)*24;
      const minutes = this.$pollUtils.getRemainingDate.inMinutes(nowDateTime, endDateTime) - this.$pollUtils.getRemainingDate.inHours(nowDateTime, endDateTime)*60;
      return this.poll?.closed ? this.$t('activity.poll.expired') : this.$t('activity.poll.remaining',{0: days, 1: hours, 2: minutes});
    },
    templateParams() {
      return this.activity && this.activity.templateParams;
    },
    pollId() {
      return this.templateParams && this.templateParams.pollId;
    },
    activityId() {
      return this.activity && this.activity.id;
    },
    scheduled() {
      return !!this.activity?.publicationStartTime;
    },
    isSpaceMember() {
      return this.activity && this.activity.activityStream && this.activity.activityStream.space && this.activity.activityStream.space.isMember;
    }
  },
  created() {
    if (this.pollId) {
      this.retrievePoll();
    }
  },
  methods: {
    retrievePoll() {
      this.loading = true;
      this.$pollService.getPollById(this.pollId)
        .then(poll => {
          this.poll = poll;
          this.storedPoll = this.copyOf(poll);
          if (!this.poll) {
            this.$root.$emit('activity-extension-abort', this.activityId);
          }
          return this.$nextTick();
        })
        .catch(() => this.$root.$emit('activity-extension-abort', this.activityId))
        .finally(() => this.loading = false);
    },
    copyOf(poll) {
      return poll && JSON.parse(JSON.stringify(poll));
    },
    selectedIds(poll) {
      return poll?.options?.filter(option => option.voted).map(option => option.id) || [];
    },
    submitVote(optionId) {
      // The whole new selection: the clicked option is toggled. On a single choice poll it replaces the vote,
      // or removes it when it is the selected one; an empty selection removes the vote
      const selected = this.selectedIds(this.poll);
      let selection = this.poll.multipleAnswers ? [...selected, optionId] : [optionId];
      if (selected.includes(optionId)) {
        selection = selected.filter(id => id !== optionId);
      }
      // Shown at once, whatever happens to the request
      this.poll.options.forEach(option => option.voted = selection.includes(option.id));
      if (this.sending) {
        // One request at a time: the latest selection waits for the one on its way, the ones in between are dropped
        this.queuedSelection = selection;
      } else {
        this.sendVotes(selection);
      }
    },
    sendVotes(selection, retried = false) {
      this.sending = true;
      return this.$pollService.updateVote(this.pollId, selection)
        .then(poll => this.sendNextVote(poll),
          error => {
            if (this.queuedSelection) {
              // A newer selection is waiting: this failure is superseded, the newer one is sent next
              return this.sendNextVote(null);
            }
            if (error?.code === 'poll.vote.conflict' && !retried) {
              // Crossed another request of the voter: once more, the server then holds the other one
              return this.sendVotes(selection, true);
            }
            // Free before anything else, so that a failure of the restoration cannot leave the clicks unsent
            this.sending = false;
            this.restoreStoredPoll(error);
          });
    },
    sendNextVote(poll) {
      if (poll) {
        this.storedPoll = this.copyOf(poll);
      }
      const selection = this.queuedSelection;
      this.queuedSelection = null;
      if (selection) {
        // This answer is superseded: it only updated the stored poll
        return this.sendVotes(selection);
      }
      if (poll) {
        // Nothing newer: the card shows the poll as the server answers
        this.poll = poll;
      }
      this.sending = false;
    },
    restoreStoredPoll(error) {
      const errorLabel = `poll.error.${error?.code}`;
      const message = error?.code && this.$te(errorLabel) ? this.$t(errorLabel) : this.$t('activity.poll.errorSubmittingVote');
      this.$root.$emit('alert-message', message, 'error');
      if (error?.code === 'poll.closed') {
        // The poll ended since the card read it: the stored copy is out of date, and only the server says
        // that a poll is closed, so it is read again. The stored copy comes back only if that read fails
        return this.$pollService.getPollById(this.pollId)
          .then(poll => {
            this.poll = poll;
            this.storedPoll = this.copyOf(poll);
          })
          .catch(() => this.poll = this.copyOf(this.storedPoll));
      }
      // Back to the poll the server has, its counts included, without asking for it again
      this.poll = this.copyOf(this.storedPoll);
    }
  }
};
</script>