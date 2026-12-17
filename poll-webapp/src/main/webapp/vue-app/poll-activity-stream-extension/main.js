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
import './initComponents.js';
import {initExtensions} from './js/pollExtensions.js';
import * as pollUtils from './js/pollUtils.js';
import * as pollService from './js/pollService.js';

// getting language of the PLF
const lang = eXo.env.portal.language || 'en';
// init Vue app when locale resources are ready
const url = `/poll/i18n/locale.portlet.Poll?lang=${lang}`;
// init Vue app when locale resources are ready
const i18nLoaded = exoi18n.loadLanguageAsync(lang, url);
i18nLoaded.then(i18n => new Vue({i18n}));

if (!Vue.prototype.$pollUtils) {
  window.Object.defineProperty(Vue.prototype, '$pollUtils', {
    value: pollUtils,
  });
}

if (!Vue.prototype.$pollService) {
  window.Object.defineProperty(Vue.prototype, '$pollService', {
    value: pollService,
  });
}

let pageApp;

// The components of the page itself, not of a card: deleting or scrolling away a card never removes them
function initPageApp() {
  if (pageApp) {
    return;
  }
  const element = document.createElement('div');
  element.setAttribute('id', 'pollPageApp');
  document.querySelector('#vuetify-apps').append(element);
  pageApp = i18nLoaded.then(i18n => Vue.createApp({
    template: '<div><poll-votes-drawer /></div>',
    vuetify: Vue.prototype.vuetifyOptions,
    i18n,
  }, element, 'Poll Page App'));
}

export function init() {
  initExtensions();
  initPageApp();
}