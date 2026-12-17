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
  <div id="poll-activity">
    <div class="poll-content">
      <div
        :id="`poll-${poll.id}-question`"
        class="question"
        v-sanitized-html="poll.question"></div>
      <div
        :role="poll.closed ? null : (poll.multipleAnswers ? 'group' : 'radiogroup')"
        :aria-labelledby="poll.closed ? null : `poll-${poll.id}-question`"
        class="answer-content">
        <!-- An open poll: each option is a radio button (single choice) or a checkbox (multiple answers) -->
        <!-- The voters are beside the radio or the checkbox, not inside it: its children are not exposed to assistive technology -->
        <div
          v-for="(answer, index) in answers"
          :key="index"
          :class="{'poll-option-has-voters': hasVoters(answer)}"
          class="poll-option-row">
          <div
            :role="poll.closed ? null : controlRole"
            :tabindex="poll.closed ? null : 0"
            :aria-checked="poll.closed ? null : String(!!answer.voted)"
            :aria-disabled="poll.closed || canVote ? null : 'true'"
            :aria-labelledby="poll.closed ? null : `poll-${poll.id}-answer-${index}`"
            :aria-describedby="!poll.closed && poll.resultsVisible ? `poll-${poll.id}-count-${index}` : null"
            :class="{ voteAnswer: true, 'poll-option-control': !poll.closed, [answer.class]: (answer.class) }"
            @click="!poll.closed && handleVote(answer)"
            @keydown.enter.space.prevent="!poll.closed && !$event.repeat && handleVote(answer)">
            <template v-if="!poll.closed">
              <div v-if="!poll.resultsVisible">
                <div
                  :title="!isSpaceMember && $t('activity.poll.not.space.member')"
                  :class="{ 'answer-cant-vote': !canVote, 'answer-no-vote no-select': true, active: answer.voted }">
                  <v-icon
                    size="14"
                    class="poll-option-icon me-2">
                    {{ controlIcon(answer) }}
                  </v-icon>
                  <span
                    :id="`poll-${poll.id}-answer-${index}`"
                    class="vote-content"
                    v-sanitized-html="answer.description"></span>
                </div>
              </div>
              <div v-else>
                <v-progress-linear
                  color="transparent"
                  height="20"
                  :class="{ 'answer-cant-vote': !canVote, 'answer': true, selected: answer.voted }"
                  rounded>
                  <template>
                    <div class="flex d-flex">
                      <v-icon
                        size="14"
                        class="poll-option-icon me-2 my-auto">
                        {{ controlIcon(answer) }}
                      </v-icon>
                      <span
                        :id="`poll-${poll.id}-answer-${index}`"
                        class="vote-content text-truncate"
                        :title="answer.description"
                        v-sanitized-html="answer.description"></span>
                      <span
                        :id="`poll-${poll.id}-count-${index}`"
                        class="vote-count ms-auto ps-3"
                        v-text="answer.votes"></span>
                    </div>
                  </template>
                </v-progress-linear>
              </div>
              <span
                :class="`voteBackground voteBackgroundPollCreator  ${!isSpaceMember && 'poll-creator-non-member'}`"
                :title="!isSpaceMember && $t('activity.poll.not.space.member')"
                :style="{ width: poll.resultsVisible ? gaugeWidth(answer) : '0%'}"></span>
            </template>

            <template v-else>
              <v-progress-linear
                color="transparent"
                height="20"
                class="answer final"
                rounded>
                <template>
                  <div class="flex d-flex">
                    <!-- Several answers were allowed: the checkbox stays in front of the result, not clickable -->
                    <v-icon
                      v-if="poll.multipleAnswers"
                      size="14"
                      class="poll-option-icon me-2 my-auto"
                      aria-hidden="true">
                      {{ controlIcon(answer) }}
                    </v-icon>
                    <span
                      :class="isMostVoted(answer) ? 'vote-content-winning text-truncate':'vote-content text-truncate' "
                      :title="answer.description"
                      v-sanitized-html="answer.description"></span>
                    <span
                      class="vote-count ms-auto ps-3"
                      v-text="answer.votes"></span>
                  </div>
                </template>
              </v-progress-linear>
              <span :class="{ voteBackground: true, selected: isMostVoted(answer) }" :style="{ width: gaugeWidth(answer) }"></span>
            </template>
          </div>
          <poll-option-voters
            v-if="hasVoters(answer)"
            :poll-id="poll.id"
            :option-name="optionName(answer)"
            :voters="answer.voters"
            :voters-count="answer.votersCount" />
        </div>
      </div>
      <div
        v-if="totalVotesShown || settings.length"
        :class="isMobile ? 'flex-column' : 'flex-row'"
        class="poll-settings d-flex text-subtitle">
        <span
          v-if="totalVotesShown"
          class="total-votes"
          v-text="totalVotesFormatted"></span>
        <!-- The settings follow the number of voters, on a second line on mobile -->
        <span
          v-if="totalVotesShown && settings.length && !isMobile"
          class="mx-1"
          aria-hidden="true">·</span>
        <span v-if="settings.length">
          <template v-for="(setting, index) in settings">
            <span
              v-if="index"
              :key="`separator-${setting.key}`"
              class="mx-1"
              aria-hidden="true">·</span>
            <span
              :key="setting.key"
              :class="setting.key"
              v-text="setting.label"></span>
          </template>
        </span>
      </div>
    </div>
  </div>
</template>

<script>
export default {
  props: {
    poll: {
      type: Object,
      default: null,
    },
    showTotalVotes: {
      type: Boolean,
      default: true
    },
    submitButtonText: {
      type: String,
      default: 'Submit'
    },
    isSpaceMember: {
      type: Boolean,
      default: false,
    },
    // The post of the poll is still scheduled: the options wait for its publication
    scheduled: {
      type: Boolean,
      default: false,
    },
  },
  computed: {
    answers() {
      return this.poll && this.poll.options;
    },
    // A member votes while the poll is open and its post is published
    canVote() {
      return this.isSpaceMember && !this.scheduled && !this.poll.closed;
    },
    controlRole() {
      return this.poll.multipleAnswers ? 'checkbox' : 'radio';
    },
    // The settings shown under the poll, in the order of the design
    settings() {
      const settings = [];
      if (this.poll.multipleAnswers) {
        settings.push({key: 'poll-multiple-answers-setting', label: this.$t('activity.poll.multipleAnswers')});
      }
      if (this.poll.votesVisible) {
        settings.push({key: 'poll-votes-visible', label: this.$t('activity.poll.votesVisible')});
      }
      return settings;
    },
    totalVotesShown() {
      return this.showTotalVotes && this.poll.resultsVisible;
    },
    totalVotesFormatted(){
      return this.$t(this.poll.totalVoters === 1 ? 'activity.poll.single.voter.label' : 'activity.poll.many.voters.label', {0: this.poll.totalVoters});
    },
    mostVotes() {
      let max = 0;
      this.answers.filter(answer => {
        if (!isNaN(answer.votes) && answer.votes > 0 && answer.votes >= max) {
          max = answer.votes;
        }
      });
      return max;
    },
    isMobile() {
      return this.$vuetify.breakpoint.name === 'xs' || this.$vuetify.breakpoint.name === 'sm';
    },
  },
  methods: {
    // Nothing is highlighted while nobody has voted: 0 is not a winning count
    isMostVoted(answer) {
      return this.mostVotes > 0 && this.mostVotes === answer.votes;
    },
    // The share of the voters who chose the option: with several answers, several gauges can be long at once
    gaugeWidth(answer) {
      return this.poll.totalVoters > 0 ? `${Math.min(100, answer.votes / this.poll.totalVoters * 100)}%` : '0%';
    },
    // Only the server decides: an option that has voters to show carries them, anonymous or hidden ones do not
    hasVoters(answer) {
      return !!answer.voters?.length;
    },
    // The name of the option as text, for the label of the avatars
    optionName(answer) {
      return new DOMParser().parseFromString(answer.description || '', 'text/html').body.textContent;
    },
    controlIcon(answer) {
      if (this.poll.multipleAnswers) {
        return answer.voted ? 'fas fa-check-square' : 'far fa-square';
      }
      return answer.voted ? 'fas fa-dot-circle' : 'far fa-circle';
    },
    handleVote(answer) {
      if (this.canVote) {
        this.$emit('submit-vote', answer.id);
      }
    }
  }
};
</script>