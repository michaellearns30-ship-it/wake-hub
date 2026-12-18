(function () {
    'use strict';

    var TYPE_LABELS = {
        gitsync: 'GitSync sync',
        notify: 'Phone notification',
        open: 'Open an app',
        tasker: 'Run a Tasker task',
        broadcast: 'Send an Android broadcast',
        freebuff: 'Send to Freebuff',
        team: 'AI team wake'
    };

    var FIELD_SPECS = {
        gitsync: {
            valueLabel: 'Repo number',
            placeholder: 'Blank = default repo',
            help: 'Leave blank for the default repo. 0 is the first repo in GitSync.',
            inputmode: 'numeric',
            extra: true,
            extraLabel: 'Commit message (optional)',
            extraPlaceholder: 'Leave blank for GitSync\'s normal message',
            extraHelp: 'Sent to GitSync as the commit message for this sync.'
        },
        notify: {
            valueLabel: 'Notification text',
            placeholder: 'Wake Hub is awake.',
            help: 'The title is the target name. Leave this blank for a default message.',
            inputmode: 'text',
            extra: false
        },
        open: {
            valueLabel: 'App package name',
            placeholder: 'com.viscouspot.gitsync',
            help: 'GitSync is com.viscouspot.gitsync. Telegram is org.telegram.messenger or org.telegram.messenger.web.',
            inputmode: 'text',
            extra: true,
            extraLabel: 'Deep link (optional)',
            extraPlaceholder: 'Leave blank to just open the app',
            extraHelp: 'A link the app understands. If it cannot open the link, Wake Hub tries the app launch, the launcher activity, and for Telegram the tg:// link.'
        },
        tasker: {
            valueLabel: 'Tasker task name',
            placeholder: 'Wake Up',
            help: 'Use the exact task name from Tasker. In Tasker, turn on Preferences > Misc > Allow External Access.',
            inputmode: 'text',
            extra: false
        },
        broadcast: {
            valueLabel: 'Broadcast action',
            placeholder: 'com.example.WAKE',
            help: 'Apps and automation tools can listen for an action like this.',
            inputmode: 'text',
            extra: true,
            extraLabel: 'Limit to package (optional)',
            extraPlaceholder: 'e.g. com.example.app',
            extraHelp: 'Leave blank for any app listening. Set a package to send only to that app.'
        },
        freebuff: {
            valueLabel: 'App package name',
            placeholder: 'com.freebuff.app',
            help: 'Freebuff is com.freebuff.app. Leave this as it is unless the package name changes.',
            inputmode: 'text',
            extra: true,
            extraLabel: 'Default words (optional)',
            extraPlaceholder: 'Leave blank to use the words after the colon',
            extraHelp: 'Used when a wake has no words after the colon. Example text: wake buffy: check the school email'
        },
        team: {
            valueLabel: 'App package name',
            placeholder: 'com.google.android.apps.bard',
            help: 'Gemini: com.google.android.apps.bard. Muse: com.facebook.stella. ChatGPT: com.openai.chatgpt. Claude: com.anthropic.claude. Grok: com.xai.grok.',
            inputmode: 'text',
            extra: true,
            extraLabel: 'Queue name',
            extraPlaceholder: 'team',
            extraHelp: 'Wake Hub reads this queue in the shared wake_queue row. A message can name this AI in "to", or sit in your own queue.'
        }
    };

    var TEAM_PRESET_IDS = ['gemini-team', 'muse-team', 'chatgpt-team', 'claude-team', 'grok-team'];
    var TEAM_PRESETS = [
        { id: 'gemini-team', name: 'Gemini', type: 'team', value: 'com.google.android.apps.bard', extra: 'team', enabled: false },
        { id: 'muse-team', name: 'Muse', type: 'team', value: 'com.facebook.stella', extra: 'team', enabled: false },
        { id: 'chatgpt-team', name: 'ChatGPT', type: 'team', value: 'com.openai.chatgpt', extra: 'team', enabled: false },
        { id: 'claude-team', name: 'Claude', type: 'team', value: 'com.anthropic.claude', extra: 'team', enabled: false },
        { id: 'grok-team', name: 'Grok', type: 'team', value: 'com.xai.grok', extra: 'team', enabled: false }
    ];

    var PACKAGE_RE = /^[A-Za-z][A-Za-z0-9_]*(\.[A-Za-z][A-Za-z0-9_]*)+$/;
    var ACTION_RE = /^[A-Za-z][A-Za-z0-9_.]{2,}$/;
    var REPO_RE = /^[0-9]{1,3}$/;
    var QUEUE_RE = /^[A-Za-z0-9][A-Za-z0-9_.-]{0,39}$/;
    var TOKEN_RE = /^[0-9]{5,15}:[A-Za-z0-9_-]{20,}$/;

    var ICONS = {
        gitsync: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><circle cx="6.5" cy="5.5" r="2.2"/><circle cx="6.5" cy="18.5" r="2.2"/><circle cx="17.5" cy="9.5" r="2.2"/><path d="M6.5 7.7v8.6M8.7 17.2c4 0 6.6-1.7 6.6-5.5"/></svg>',
        notify: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M6 10a6 6 0 0 1 12 0c0 4 1.6 5.4 2.2 6H3.8C4.4 15.4 6 14 6 10z"/><path d="M9.5 19.2a2.7 2.7 0 0 0 5 0"/></svg>',
        open: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M9 5H5.8A1.8 1.8 0 0 0 4 6.8v11.4A1.8 1.8 0 0 0 5.8 20h11.4a1.8 1.8 0 0 0 1.8-1.8V15"/><path d="M13.5 4H20v6.5M20 4l-8.2 8.2"/></svg>',
        tasker: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M13 2.8 4.8 13.4h6L10.6 21.2l8.6-11h-6.3z"/></svg>',
        broadcast: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><circle cx="12" cy="12" r="2.1"/><path d="M7.7 7.7a6.1 6.1 0 0 0 0 8.6M16.3 7.7a6.1 6.1 0 0 1 0 8.6M4.6 4.6a10.5 10.5 0 0 0 0 14.8M19.4 4.6a10.5 10.5 0 0 1 0 14.8"/></svg>',
        alert: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M12 8v5M12 16.5v.1"/><path d="M10.3 3.7 2.6 17.2A2 2 0 0 0 4.3 20h15.4a2 2 0 0 0 1.7-2.8L13.7 3.7a2 2 0 0 0-3.4 0z"/></svg>',
        send: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M21 3 10.5 13.5M21 3l-6.6 18-3.9-7.5L3 9.6z"/></svg>',
        pause: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" aria-hidden="true"><path d="M9 5v14M15 5v14"/></svg>',
        wifi: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M3 9a14 14 0 0 1 18 0M6 12.7a9.2 9.2 0 0 1 12 0M9 16.2a4.6 4.6 0 0 1 6 0M12 19.5v.1"/></svg>',
        bell: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M6 10a6 6 0 0 1 12 0c0 4 1.6 5.4 2.2 6H3.8C4.4 15.4 6 14 6 10z"/><path d="M9.5 19.2a2.7 2.7 0 0 0 5 0"/></svg>',
        layers: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="m12 3 9 5-9 5-9-5z"/><path d="m3 13 9 5 9-5"/></svg>',
        battery: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><rect x="3" y="7.5" width="15" height="9" rx="2"/><path d="M21 10.5v3M6.5 10.5v3"/></svg>',
        check: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.6" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="m5 12.5 4.3 4.3L19 6.8"/></svg>',
        cross: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round" aria-hidden="true"><path d="M6.5 6.5l11 11M17.5 6.5l-11 11"/></svg>',
        plus: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true"><path d="M12 5v14M5 12h14"/></svg>'
    };

    var bridge = window.WakeHub || createPreviewBridge();

    var state = null;
    var lastSignature = '';
    var activeModal = null;
    var lastFocus = null;
    var editingId = null;
    var formEnabled = true;
    var deleteArmed = false;
    var deleteTimer = null;
    var wakeBusy = false;
    var wakeStartedAt = 0;
    var teamBusy = false;
    var teamStartedAt = 0;
    var toastTimer = null;
    var pollTimer = null;
    var openChecks = {};

    var $ = function (id) { return document.getElementById(id); };
    var wakeBtn = $('wakeBtn');
    var wakeTitle = $('wakeTitle');
    var wakeMeta = $('wakeMeta');
    var statusPill = $('statusPill');
    var statusLabel = $('statusLabel');
    var heroCopy = $('heroCopy');
    var lastWakeLine = $('lastWakeLine');
    var setupArea = $('setupArea');
    var targetsList = $('targetsList');
    var targetCount = $('targetCount');
    var wakeLog = $('wakeLog');
    var previewBanner = $('previewBanner');
    var versionText = $('versionText');
    var toastEl = $('toast');
    var settingsModal = $('settingsModal');
    var targetModal = $('targetModal');
    var tokenInput = $('tokenInput');
    var tokenHelp = $('tokenHelp');
    var listenerSwitch = $('listenerSwitch');
    var listenerSub = $('listenerSub');
    var botLine = $('botLine');
    var botNameSettings = $('botNameSettings');
    var chatActions = $('chatActions');
    var settingsError = $('settingsError');
    var nameInput = $('targetName');
    var typeSelect = $('targetType');
    var valueInput = $('targetValue');
    var valueLabel = $('valueLabel');
    var valueHelp = $('valueHelp');
    var extraWrap = $('extraWrap');
    var extraInput = $('targetExtra');
    var extraLabel = $('extraLabel');
    var extraHelp = $('extraHelp');
    var targetError = $('targetError');
    var targetModalTitle = $('targetModalTitle');
    var formEnabledSwitch = $('formEnabledSwitch');
    var deleteTargetBtn = $('deleteTargetBtn');
    var closeSettingsBtn = $('closeSettingsBtn');
    var openCheckWrap = $('openCheckWrap');
    var openCheckResult = $('openCheckResult');
    var helperBlock = $('helperBlock');
    var helperHelp = $('helperHelp');
    var helperBtn = $('helperBtn');
    var teamList = $('teamList');
    var teamCount = $('teamCount');
    var teamNotice = $('teamNotice');
    var teamReport = $('teamReport');
    var teamWakeBtn = $('teamWakeBtn');

    // ---------------------------------------------------------------------
    // Browser preview. Used only when the native WakeHub bridge is absent.
    // ---------------------------------------------------------------------

    function createPreviewBridge() {
        var params = new URLSearchParams(window.location.search);
        var mode = params.get('preview') || 'default';
        var installedApps = { gitsync: true, telegram: true, tasker: false };
        var pv = {
            preview: true,
            version: '0.3.1',
            tokenSet: true,
            tokenHint: '••••7kQ2',
            botUsername: 'wake_hub_demo_bot',
            linked: true,
            enabled: true,
            serviceRunning: true,
            status: 'listening',
            detail: 'Linked. Send "wake all" any time.',
            lastPollAt: 0,
            permissions: { notifications: true, overlay: true, battery: true, accessibility: true, notificationAccess: true },
            targets: [
                { id: 'phone-notification', name: 'Phone notification', type: 'notify', value: 'Wake Hub is awake.', extra: '', enabled: true },
                { id: 'gitsync-sync', name: 'GitSync sync', type: 'gitsync', value: '', extra: '', enabled: true },
                { id: 'telegram-open', name: 'Open Telegram', type: 'open', value: 'org.telegram.messenger', extra: '', enabled: false },
                { id: 'tasker-task', name: 'Tasker task', type: 'tasker', value: 'Wake Up', extra: '', enabled: false },
                { id: 'freebuff-send', name: 'Buffy', type: 'freebuff', value: 'com.freebuff.app', extra: '', enabled: false }
            ].concat(TEAM_PRESETS.map(function (t) { return Object.assign({}, t); })),
            lastWake: null,
            lastTeamWake: null,
            teamCount: 0,
            needsTeamHelper: false
        };

        if (mode === 'setup') {
            pv.tokenSet = false;
            pv.tokenHint = '';
            pv.botUsername = '';
            pv.linked = false;
            pv.serviceRunning = false;
            pv.status = 'no_token';
            pv.detail = 'Add your Telegram bot token to start.';
            pv.permissions = { notifications: false, overlay: false, battery: false, accessibility: false, notificationAccess: false };
        } else if (mode === 'reliability') {
            pv.targets[2].enabled = true;
            pv.permissions.overlay = false;
            pv.permissions.battery = false;
            pv.permissions.accessibility = false;
            pv.permissions.notificationAccess = false;
        }

        function readyInstalled(pkg) {
            return pkg === 'com.viscouspot.gitsync'
                || pkg === 'org.telegram.messenger'
                || pkg === 'com.google.android.apps.bard'
                || pkg === 'com.openai.chatgpt'
                || pkg === 'com.facebook.stella';
        }

        function hasSharePreview(pkg) {
            return pkg === 'com.google.android.apps.bard' || pkg === 'com.openai.chatgpt';
        }

        function recompute() {
            var needsOverlay = false;
            var needsHelper = false;
            var needsTeamHelper = false;
            var enabledCount = 0;
            var teamCount = 0;
            pv.targets.forEach(function (t) {
                if (t.enabled && t.type !== 'team') enabledCount++;
                if (t.type === 'notify') {
                    t.ready = pv.permissions.notifications;
                    t.readiness = t.ready ? 'Ready' : 'Notifications off';
                } else if (t.type === 'open') {
                    t.ready = true;
                    t.readiness = readyInstalled(t.value) ? 'Installed' : 'Will try to open';
                    if (t.enabled && !pv.permissions.overlay) needsOverlay = true;
                } else if (t.type === 'gitsync') {
                    t.ready = installedApps.gitsync;
                    t.readiness = t.ready ? 'GitSync installed' : 'GitSync not installed';
                } else if (t.type === 'tasker') {
                    t.ready = installedApps.tasker;
                    t.readiness = t.ready ? 'Tasker installed' : 'Tasker not installed';
                } else if (t.type === 'freebuff') {
                    t.ready = !!pv.permissions.accessibility;
                    t.readiness = t.ready ? 'Helper on' : 'Helper off';
                    if (t.enabled && !pv.permissions.accessibility) needsHelper = true;
                } else if (t.type === 'team') {
                    var installed = readyInstalled(t.value);
                    var share = installed && hasSharePreview(t.value);
                    t.shareRoute = share;
                    t.ready = installed && (share || !!pv.permissions.accessibility);
                    if (!installed) t.readiness = 'App not installed';
                    else if (share) t.readiness = 'Installed · share route';
                    else if (pv.permissions.accessibility) t.readiness = 'Installed · helper typing';
                    else t.readiness = 'Installed · helper off';
                    if (t.enabled) {
                        teamCount++;
                        if (installed && !share && !pv.permissions.accessibility) needsTeamHelper = true;
                    }
                } else {
                    t.ready = true;
                    t.readiness = 'Ready';
                }
            });
            pv.enabledCount = enabledCount;
            pv.teamCount = teamCount;
            pv.needsOverlay = needsOverlay;
            pv.needsHelper = needsHelper;
            pv.needsTeamHelper = needsTeamHelper;
        }

        function snapshot() {
            recompute();
            return JSON.stringify(pv);
        }

        function error(message) {
            return JSON.stringify({ error: message });
        }

        function previewMessage(t, ok) {
            if (!ok) {
                if (t.type === 'notify') return 'Allow notifications first.';
                if (t.type === 'tasker') return 'Tasker is not installed.';
                if (t.type === 'gitsync') return 'GitSync is not installed.';
                if (t.type === 'open') {
                    var reason = 'Package not visible: Wake Hub cannot see ' + t.value + '.';
                    if (!pv.permissions.overlay) {
                        reason += ' Also allow "Display over other apps" for Wake Hub.';
                    }
                    return 'Could not open. ' + reason;
                }
                if (t.type === 'freebuff') {
                    return 'Could not send. Turn on the Wake Hub helper in Accessibility settings.';
                }
                return 'Could not run.';
            }
            if (t.type === 'notify') return 'Notification shown.';
            if (t.type === 'gitsync') return 'Sync request sent to GitSync.';
            if (t.type === 'open') return t.extra
                ? 'Working. Opened with the deep link.'
                : 'Working. Opened with the launch intent.';
            if (t.type === 'tasker') return 'Sent task "' + t.value + '" to Tasker.';
            if (t.type === 'freebuff') return t.extra
                ? 'Sent to Freebuff: ' + t.extra
                : 'Opened Freebuff. No words to send.';
            return 'Broadcast sent.';
        }

        recompute();

        return {
            getState: function () {
                return JSON.stringify(pv);
            },
            saveToken: function (token) {
                token = String(token || '').trim();
                if (!TOKEN_RE.test(token)) {
                    return error('That does not look like a Telegram bot token. Copy the whole token from BotFather, for example 123456789:AA...');
                }
                pv.tokenSet = true;
                pv.tokenHint = '••••' + token.slice(-4);
                pv.enabled = true;
                pv.serviceRunning = true;
                pv.linked = false;
                pv.status = 'waiting';
                pv.botUsername = 'wake_hub_demo_bot';
                pv.detail = 'Text "wake all" to @wake_hub_demo_bot to link this phone.';
                return snapshot();
            },
            saveTargets: function (raw) {
                try {
                    var list = JSON.parse(raw);
                    if (!Array.isArray(list)) return error('Could not read the wake list.');
                    if (list.length > 20) return error('Keep the list to 20 targets or fewer.');
                    var ids = {};
                    var clean = [];
                    for (var i = 0; i < list.length; i++) {
                        var t = list[i];
                        var draft = {
                            id: String(t.id || makeId()),
                            name: String(t.name || '').trim(),
                            type: String(t.type || '').trim(),
                            value: String(t.value || '').trim(),
                            extra: String(t.extra || '').trim(),
                            enabled: !!t.enabled
                        };
                        var problem = validateTargetDraft(draft);
                        if (problem) return error(problem);
                        if (ids[draft.id]) return error('Two targets have the same id. Remove one and add it again.');
                        ids[draft.id] = true;
                        clean.push(draft);
                    }
                    pv.targets = clean;
                    return snapshot();
                } catch (e) {
                    return error('Could not read the wake list.');
                }
            },
            setEnabled: function (on) {
                if (on && !pv.tokenSet) return error('Add a Telegram bot token first.');
                pv.enabled = !!on;
                if (!pv.tokenSet) {
                    pv.serviceRunning = false;
                    pv.status = 'no_token';
                } else if (pv.enabled) {
                    pv.serviceRunning = true;
                    pv.status = pv.linked ? 'listening' : 'waiting';
                    pv.detail = pv.linked
                        ? 'Linked. Send "wake all" any time.'
                        : 'Text "wake all" to @' + (pv.botUsername || 'your bot') + ' to link this phone.';
                } else {
                    pv.serviceRunning = false;
                    pv.status = 'paused';
                    pv.detail = 'The phone listener is off.';
                }
                return snapshot();
            },
            retryListener: function () {
                if (!pv.tokenSet) return error('Add a Telegram bot token first.');
                pv.enabled = true;
                pv.serviceRunning = true;
                pv.status = pv.linked ? 'listening' : 'waiting';
                pv.detail = pv.linked
                    ? 'Linked. Send "wake all" any time.'
                    : 'Text "wake all" to @' + (pv.botUsername || 'your bot') + ' to link this phone.';
                return snapshot();
            },
            resetChat: function () {
                pv.linked = false;
                if (pv.tokenSet && pv.enabled) {
                    pv.status = 'waiting';
                    pv.detail = 'Text "wake all" to @' + (pv.botUsername || 'your bot') + ' to link this phone.';
                }
                return snapshot();
            },
            wakeAll: function () {
                var selected = pv.targets.filter(function (t) { return t.enabled && t.type !== 'team'; });
                var now = Date.now();
                var time = formatTime(now);
                var results = selected.map(function (t) {
                    var ok = true;
                    if (t.type === 'notify') ok = !!pv.permissions.notifications;
                    else if (t.type === 'gitsync') ok = !!installedApps.gitsync;
                    else if (t.type === 'open') ok = readyInstalled(t.value);
                    else if (t.type === 'tasker') ok = !!installedApps.tasker;
                    else if (t.type === 'freebuff') ok = !!pv.permissions.accessibility;
                    return { id: t.id, name: t.name, type: t.type, ok: ok, message: previewMessage(t, ok) };
                });
                var okCount = results.filter(function (r) { return r.ok; }).length;
                var summary = selected.length
                    ? 'Woken ' + okCount + ' of ' + selected.length + ' at ' + time + '.'
                    : 'No targets are switched on.';
                setTimeout(function () {
                    pv.lastWake = {
                        at: now,
                        time: time,
                        source: 'button',
                        filter: 'all',
                        summary: summary,
                        okCount: okCount,
                        total: selected.length,
                        results: results
                    };
                }, 750);
                return JSON.stringify({ ok: true });
            },
            addTeamPresets: function () {
                var have = {};
                pv.targets.forEach(function (t) { have[t.id] = true; });
                TEAM_PRESETS.forEach(function (p) {
                    if (!have[p.id] && pv.targets.length < 20) pv.targets.push(Object.assign({}, p));
                });
                return snapshot();
            },
            wakeTeam: function () {
                var selected = pv.targets.filter(function (t) { return t.enabled && t.type === 'team'; });
                var now = Date.now();
                var time = formatTime(now);
                var results = selected.map(function (t) {
                    var installed = readyInstalled(t.value);
                    var share = installed && hasSharePreview(t.value);
                    var ok = installed && (share || !!pv.permissions.accessibility);
                    var status = !installed || !ok ? 'failed' : 'sent';
                    var message = !installed ? 'App not installed.'
                        : ok ? (share ? 'Sent by share.' : 'Sent by helper typing.')
                        : 'No share-to-chat route for ' + t.value + '. Turn on the Wake Hub helper in Accessibility settings.';
                    return { id: t.id, name: t.name, type: 'team', status: status, ok: ok, message: message, route: share ? 'share' : 'helper' };
                });
                var sent = results.filter(function (r) { return r.ok; }).length;
                var failed = results.length - sent;
                var summary = selected.length
                    ? 'Team wake at ' + time + ': sent ' + sent + ' of ' + selected.length + '.'
                    : 'No AI team targets are switched on.';
                setTimeout(function () {
                    pv.lastTeamWake = {
                        at: now, time: time, source: 'button', filter: 'team',
                        summary: summary, okCount: sent, failedCount: failed,
                        skippedCount: 0, total: selected.length, results: results
                    };
                }, 750);
                return JSON.stringify({ ok: true });
            },
            checkOpen: function (pkg) {
                pkg = String(pkg || '').trim();
                var visible = readyInstalled(pkg);
                var path = visible ? '/data/app/~~preview/' + pkg + '/base.apk' : 'not found';
                var activity = 'none';
                if (pkg === 'org.telegram.messenger') activity = 'org.telegram.ui.LaunchActivity';
                else if (pkg === 'com.viscouspot.gitsync') activity = 'com.viscouspot.gitsync.MainActivity';
                var share = visible && hasSharePreview(pkg);
                var lines = [
                    'Checked package: ' + pkg,
                    'Package visible: ' + (visible ? 'yes' : 'no'),
                    'Package path: ' + path,
                    'Launch activity: ' + activity,
                    'Launch intent: ' + (visible ? 'yes' : 'no'),
                    'Display over other apps: ' + (pv.permissions.overlay ? 'on' : 'off'),
                    'Share-to-chat route (ACTION_SEND text): ' + (share ? 'yes' : 'no')
                ];
                if (!share) {
                    lines.push('No share-to-chat route. Wake Hub will use the accessibility helper to type and tap Send for an AI team target.');
                }
                var others = [];
                if (!visible && pkg.indexOf('telegram') >= 0) {
                    others = ['org.telegram.messenger.web'];
                }
                if (!visible) {
                    lines.push('Package not visible: Wake Hub cannot see ' + pkg + '.');
                    lines.push('Wake Hub sees this package name: ' + pkg);
                    lines.push('Other Telegram-like packages visible: ' + (others.length ? others.join(', ') : 'none'));
                    lines.push('Check the package name. A work profile or app clone may hide this app.');
                }
                return JSON.stringify({
                    package: pkg,
                    visible: visible,
                    path: path,
                    launchActivity: activity,
                    launchIntent: visible,
                    overlay: !!pv.permissions.overlay,
                    shareRoute: share,
                    otherPackages: others,
                    lines: lines
                });
            },
            openPermission: function (kind) {
                if (kind === 'notifications' || kind === 'overlay' || kind === 'battery' || kind === 'accessibility') {
                    pv.permissions[kind] = true;
                }
                return snapshot();
            },
            openBot: function () {
                return JSON.stringify({ ok: true });
            }
        };
    }

    // ---------------------------------------------------------------------
    // Helpers
    // ---------------------------------------------------------------------

    function escapeHtml(value) {
        return String(value == null ? '' : value).replace(/[&<>"']/g, function (c) {
            return { '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c];
        });
    }

    function makeId() {
        return 't_' + Math.random().toString(36).slice(2, 12);
    }

    function formatTime(ts) {
        var d = new Date(ts);
        var hh = String(d.getHours()).padStart(2, '0');
        var mm = String(d.getMinutes()).padStart(2, '0');
        return hh + ':' + mm;
    }

    function sourceLabel(source) {
        if (source === 'telegram') return 'from Telegram';
        if (source === 'ntfy') return 'from ntfy';
        if (source === 'button') return 'from the button';
        return source ? 'from ' + source : 'unknown source';
    }

    function iconFor(type) {
        if (type === 'freebuff') return ICONS.send;
        if (type === 'team') return ICONS.layers;
        return ICONS[type] || ICONS.notify;
    }

    function typeClass(type) {
        return TYPE_LABELS[type] ? type : 'notify';
    }

    function describeTarget(t) {
        switch (t.type) {
            case 'gitsync':
                return 'GitSync sync' + (t.value ? ' · repo ' + t.value : '') + (t.extra ? ' · custom message' : '');
            case 'notify':
                return t.value ? 'Shows: ' + t.value : 'Shows a notification';
            case 'open':
                return 'Opens ' + t.value + (t.extra ? ' with a deep link' : '');
            case 'tasker':
                return 'Tasker task "' + t.value + '"';
            case 'broadcast':
                return 'Broadcast ' + t.value + (t.extra ? ' to ' + t.extra : '');
            case 'freebuff':
                return 'Opens Freebuff and sends the wake words' + (t.extra ? ' · default words set' : '');
            case 'team':
                return t.value + ' · queue ' + (t.extra || 'team');
            default:
                return t.type || '';
        }
    }

    function cleanTarget(t) {
        return {
            id: t.id,
            name: t.name,
            type: t.type,
            value: t.value || '',
            extra: t.extra || '',
            enabled: !!t.enabled
        };
    }

    function listenerInfo(s) {
        if (s.status === 'no_token') {
            return { tone: 'off', label: 'Not connected', copy: 'Connect your Telegram bot once. Then one text wakes this phone.' };
        }
        if (s.status === 'paused') {
            return { tone: 'off', label: 'Paused', copy: 'The listener is paused. Turn it on in Telegram settings.' };
        }
        if (s.status === 'starting') {
            return { tone: 'pending', label: 'Starting…', copy: 'Connecting the phone listener to Telegram.' };
        }
        if (s.status === 'offline') {
            return { tone: 'warn', label: 'Offline', copy: 'Telegram is not answering. Wake Hub keeps retrying.' };
        }
        if (s.status === 'error') {
            return { tone: 'error', label: 'Needs attention', copy: escapeHtml(s.detail || 'Open Telegram settings and check the bot token.') };
        }
        var bot = s.botUsername
            ? '<button type="button" class="bot-link" data-action="open-bot">@' + escapeHtml(s.botUsername) + '</button>'
            : 'your bot';
        if (!s.linked) {
            return { tone: 'live', label: 'Listening', copy: 'Text <span class="cmd">wake all</span> to ' + bot + ' once to link this chat.' };
        }
        return { tone: 'live', label: 'Listening', copy: 'Text <span class="cmd">wake all</span> to ' + bot + ' and the list runs.' };
    }

    function validateTargetDraft(t) {
        if (!t.name) return 'Add a name.';
        if (t.name.length > 40) return 'Keep the name under 40 characters.';
        if (/[\r\n]/.test(t.name)) return 'Keep the name on one line.';
        if (!TYPE_LABELS[t.type]) return 'Pick an action type.';
        if (t.value.length > 300) return 'That value is too long.';
        if (t.extra.length > 300) return 'That extra value is too long.';
        if (t.type === 'open' && !PACKAGE_RE.test(t.value)) return 'Enter an app package like com.viscouspot.gitsync.';
        if (t.type === 'gitsync' && t.value && !REPO_RE.test(t.value)) return 'Repo number must be 0, 1, 2 and so on, or blank.';
        if (t.type === 'tasker') {
            if (!t.value) return 'Enter the Tasker task name.';
            if (t.value.length > 80) return 'Keep the Tasker task name under 80 characters.';
            if (/[\r\n]/.test(t.value)) return 'Keep the task name on one line.';
        }
        if (t.type === 'broadcast') {
            if (!ACTION_RE.test(t.value)) return 'Enter a broadcast action like com.example.WAKE.';
            if (t.extra && !PACKAGE_RE.test(t.extra)) return 'The package must look like com.example.app, or be blank.';
        }
        if (t.type === 'freebuff' && !PACKAGE_RE.test(t.value)) {
            return 'Enter an app package like com.freebuff.app.';
        }
        if (t.type === 'team') {
            if (!PACKAGE_RE.test(t.value)) return 'Enter an app package like com.google.android.apps.bard.';
            if (t.extra && !QUEUE_RE.test(t.extra)) return 'Queue name can use letters, numbers, dots, dashes and underscores, up to 40 characters.';
        }
        return null;
    }

    function renderCheckResult(res, context) {
        var lines = res && Array.isArray(res.lines) ? res.lines : [];
        var others = res && !res.visible && Array.isArray(res.otherPackages) ? res.otherPackages : [];
        var html = '<strong>Check result</strong><ul class="check-lines">';
        lines.forEach(function (line) {
            if (others.length && line.indexOf('Other Telegram-like packages visible:') === 0) {
                html += '<li class="check-other"><span class="check-other-label">Other Telegram-like packages visible:</span>';
                others.forEach(function (pkg) {
                    var source = context && context.source === 'list' ? 'list' : 'editor';
                    html += '<span class="check-use-row"><code class="check-pkg">' + escapeHtml(pkg) + '</code>'
                        + '<button class="check-use-btn" type="button" data-action="use-package" data-pkg="' + escapeHtml(pkg) + '"'
                        + ' data-source="' + source + '"'
                        + (source === 'list' ? ' data-id="' + escapeHtml(context.id) + '"' : '')
                        + ' aria-label="Use ' + escapeHtml(pkg) + '">Use</button></span>';
                });
                html += '</li>';
            } else {
                html += '<li>' + escapeHtml(line) + '</li>';
            }
        });
        html += '</ul>';
        return html;
    }

    function setEditorCheck(res) {
        if (!openCheckResult) return;
        if (!res) {
            openCheckResult.hidden = true;
            openCheckResult.innerHTML = '';
            return;
        }
        openCheckResult.innerHTML = renderCheckResult(res, { source: 'editor' });
        openCheckResult.hidden = false;
    }

    function runOpenCheck(source, id, pkg) {
        pkg = String(pkg || '').trim();
        if (!PACKAGE_RE.test(pkg)) {
            var problem = 'Enter an app package like com.viscouspot.gitsync.';
            if (source === 'editor') setTargetError(problem); else showToast(problem);
            return;
        }
        var raw;
        try {
            raw = bridge.checkOpen(pkg);
        } catch (e) {
            var failed = 'Could not check that app.';
            if (source === 'editor') setTargetError(failed); else showToast(failed);
            return;
        }
        var res;
        try {
            res = JSON.parse(raw);
        } catch (e) {
            res = { error: 'The app sent an unexpected reply.' };
        }
        if (res && res.error) {
            if (source === 'editor') setTargetError(res.error); else showToast(res.error);
            return;
        }
        if (source === 'editor') {
            if (activeModal !== 'targetModal') return;
            setTargetError('');
            setEditorCheck(res);
        } else {
            openChecks[id] = res;
            renderTargets();
            renderTeam();
        }
    }

    function showToast(message) {
        if (!toastEl || !message) return;
        toastEl.textContent = message;
        toastEl.classList.add('show');
        clearTimeout(toastTimer);
        toastTimer = setTimeout(function () { toastEl.classList.remove('show'); }, 3400);
    }

    function readState() {
        try {
            var next = JSON.parse(bridge.getState());
            if (!next || typeof next !== 'object') return null;
            if (next.error) {
                showToast(next.error);
                return null;
            }
            return next;
        } catch (e) {
            return null;
        }
    }

    function signatureFor(obj) {
        try {
            return JSON.stringify(Object.assign({}, obj, { lastPollAt: 0 }));
        } catch (e) {
            return '';
        }
    }

    function applyState(next, force) {
        if (!next || next.error) return;
        state = next;
        if (wakeBusy && state.lastWake && state.lastWake.at !== wakeStartedAt) {
            finishWake();
        }
        if (teamBusy && state.lastTeamWake && state.lastTeamWake.at !== teamStartedAt) {
            finishTeamWake();
        }
        var sig = signatureFor(state);
        if (force || sig !== lastSignature) {
            lastSignature = sig;
            render();
        } else if (activeModal === 'settingsModal') {
            renderSettingsDynamic();
        }
    }

    function refresh(force) {
        applyState(readState(), force);
    }

    function applyStateResponse(raw, toastMessage) {
        var res;
        try {
            res = JSON.parse(raw);
        } catch (e) {
            showToast('The app sent an unexpected reply.');
            return null;
        }
        if (res && res.error) {
            showToast(res.error);
            return null;
        }
        applyState(res, true);
        if (toastMessage) showToast(toastMessage);
        return res;
    }

    function callState(method, arg, toastMessage) {
        var raw;
        try {
            raw = (arg === undefined) ? bridge[method]() : bridge[method](arg);
        } catch (e) {
            showToast('The app did not answer.');
            return null;
        }
        return applyStateResponse(raw, toastMessage);
    }

    function saveTargetsList(list, onError) {
        var res;
        try {
            res = JSON.parse(bridge.saveTargets(JSON.stringify(list)));
        } catch (e) {
            res = { error: 'Could not save the wake list.' };
        }
        if (res && res.error) {
            if (onError) onError(res.error); else showToast(res.error);
            return null;
        }
        applyState(res, true);
        return res;
    }

    // ---------------------------------------------------------------------
    // Rendering
    // ---------------------------------------------------------------------

    function render() {
        if (!state) return;
        previewBanner.hidden = !state.preview;
        if (state.preview) {
            previewBanner.textContent = 'Browser preview — sample data, not connected to Telegram. Install the APK for the live listener.';
        }
        renderHeroMeta();
        renderSetup();
        renderTargets();
        renderTeam();
        renderWakeLog();
        updateWakeButton();
        updateTeamButton();
        versionText.textContent = state.version ? 'v' + state.version : '';
        if (activeModal === 'settingsModal') renderSettingsDynamic();
        if (activeModal === 'targetModal') updateHelperBlock();
    }

    function renderHeroMeta() {
        var info = listenerInfo(state);
        statusPill.className = 'status-pill ' + info.tone;
        statusLabel.textContent = info.label;
        heroCopy.innerHTML = info.copy;
        var w = state.lastWake;
        lastWakeLine.textContent = w ? w.time + ' · ' + sourceLabel(w.source) : 'Never yet';
    }

    function renderSetup() {
        var html = '';
        var s = state;

        if (!s.tokenSet) {
            html += '<div class="setup-wrap"><section class="card connect-card">'
                + '<div class="card-kicker">Step 1 of 2</div>'
                + '<h2>Connect Telegram</h2>'
                + '<p>Wake Hub reads your own Telegram bot. The bot token stays on this phone and is used only to talk to Telegram.</p>'
                + '<button class="btn primary" type="button" data-action="edit-token">Connect Telegram</button>'
                + '<details class="how"><summary>How do I get a bot token?</summary><ol>'
                + '<li>In Telegram, open <b>@BotFather</b> and send <span class="cmd">/newbot</span>.</li>'
                + '<li>Pick a name, then a username ending in <b>bot</b>.</li>'
                + '<li>Copy the token BotFather sends.</li>'
                + '<li>Come back here, tap <b>Connect Telegram</b>, and paste it.</li>'
                + '</ol></details>'
                + '</section></div>';
            setupArea.innerHTML = html;
            return;
        }

        if (s.status === 'error') {
            html += '<div class="notice error">'
                + '<span class="notice-icon">' + ICONS.alert + '</span>'
                + '<span class="notice-copy"><strong>Listener needs attention</strong><span>' + escapeHtml(s.detail) + '</span></span>'
                + '<button class="btn ghost small" type="button" data-action="edit-token">Edit token</button>'
                + '<button class="btn primary small" type="button" data-action="retry-listener">Try again</button>'
                + '</div>';
        } else if (s.status === 'offline') {
            html += '<div class="notice warn">'
                + '<span class="notice-icon">' + ICONS.wifi + '</span>'
                + '<span class="notice-copy"><strong>Telegram is not answering</strong><span>' + escapeHtml(s.detail) + '</span></span>'
                + '<button class="btn ghost small" type="button" data-action="retry-listener">Try again</button>'
                + '</div>';
        } else if (s.status === 'paused') {
            html += '<div class="notice off">'
                + '<span class="notice-icon">' + ICONS.pause + '</span>'
                + '<span class="notice-copy"><strong>The listener is off</strong><span>Texts will not wake anything until you turn it back on.</span></span>'
                + '<button class="btn primary small" type="button" data-action="enable-listener">Turn on</button>'
                + '</div>';
        } else if (s.enabled && !s.linked && (s.status === 'waiting' || s.status === 'listening')) {
            var botName = s.botUsername ? '@' + s.botUsername : 'your bot';
            html += '<div class="notice live">'
                + '<span class="notice-icon">' + ICONS.send + '</span>'
                + '<span class="notice-copy"><strong>One step left: link your chat</strong><span>Send <span class="cmd">wake all</span> to ' + escapeHtml(botName) + ' in Telegram. The first wake links this chat to the phone.</span></span>'
                + (s.botUsername ? '<button class="btn primary small" type="button" data-action="open-bot">Open Telegram</button>' : '')
                + '</div>';
        }

        var p = s.permissions || {};
        var rows = [];
        if (!p.notifications) {
            rows.push({ kind: 'notifications', icon: ICONS.bell, title: 'Allow notifications', text: 'Needed for wake notifications and the "listening" notice.' });
        }
        if (s.needsOverlay && !p.overlay) {
            rows.push({ kind: 'overlay', icon: ICONS.layers, title: 'Display over other apps', text: 'Lets Wake Hub open apps when a Telegram text arrives.' });
        }
        if (s.needsHelper && !p.accessibility) {
            rows.push({ kind: 'accessibility', icon: ICONS.send, title: 'Turn on the Freebuff helper', text: 'Lets Wake Hub type your words into Freebuff and tap Send.' });
        }
        if (!p.notificationAccess) {
            rows.push({ kind: 'ntfy', icon: ICONS.bell, title: 'Allow ntfy wakes', text: 'Lets the Buffy Bubble Wake button send "check bubble" to Freebuff.' });
        }
        if (!p.battery) {
            rows.push({ kind: 'battery', icon: ICONS.battery, title: 'Keep the listener awake', text: 'Stop Android from putting Wake Hub to sleep in the background.' });
        }
        if (rows.length) {
            html += '<section class="card health-card">'
                + '<h2 class="health-title">Make it reliable</h2>'
                + '<p class="section-sub">A couple of phone settings keep the listener working with the screen off.</p>';
            rows.forEach(function (r) {
                html += '<div class="health-row">'
                    + '<span class="health-icon">' + r.icon + '</span>'
                    + '<span class="health-copy"><strong>' + escapeHtml(r.title) + '</strong><span>' + escapeHtml(r.text) + '</span></span>'
                    + '<button class="btn ghost small" type="button" data-action="open-permission" data-kind="' + r.kind + '">Allow</button>'
                    + '</div>';
            });
            html += '</section>';
        }

        setupArea.innerHTML = html ? '<div class="setup-wrap">' + html + '</div>' : '';
    }

    function lastResultFor(id) {
        var w = state.lastWake;
        if (w && Array.isArray(w.results)) {
            for (var i = 0; i < w.results.length; i++) {
                if (w.results[i].id === id) return w.results[i];
            }
        }
        var tw = state.lastTeamWake;
        if (tw && Array.isArray(tw.results)) {
            for (var j = 0; j < tw.results.length; j++) {
                if (tw.results[j].id === id) return tw.results[j];
            }
        }
        return null;
    }

    function targetStateClass(t, last) {
        if (!t.enabled) return 'muted';
        if (last && !last.ok) return 'warn';
        return t.ready ? 'ok' : 'warn';
    }

    function targetStateLine(t, last) {
        if (!t.enabled) return 'Off';
        var line = t.readiness || 'Ready';
        if (last) {
            if (last.status === 'skipped') line += ' · no message';
            else line += last.ok ? ' · last OK' : ' · last failed';
        }
        return line;
    }

    function canCheckTarget(t) {
        return t.type === 'open' || t.type === 'freebuff' || t.type === 'team';
    }

    function targetRowHtml(t, last) {
        var stateClass = targetStateClass(t, last);
        var name = escapeHtml(t.name);
        var id = escapeHtml(t.id);
        var canCheck = canCheckTarget(t);
        return '<li class="target' + (t.enabled ? '' : ' is-off') + '" data-id="' + id + '">'
            + '<button class="target-main" type="button" data-action="edit-target" data-id="' + id + '" aria-label="Edit ' + name + '">'
            + '<span class="type-tile type-' + typeClass(t.type) + '">' + iconFor(t.type) + '</span>'
            + '<span class="target-copy">'
            + '<span class="target-name">' + name + '</span>'
            + '<span class="target-desc">' + escapeHtml(describeTarget(t)) + '</span>'
            + '<span class="target-state ' + stateClass + '">' + escapeHtml(targetStateLine(t, last)) + '</span>'
            + '</span>'
            + '</button>'
            + '<span class="target-tail">'
            + (canCheck ? '<button class="check-mini" type="button" data-action="check-open" data-source="list" data-id="' + id + '" aria-label="Check ' + name + '">Check</button>' : '')
            + '<button class="switch' + (t.enabled ? ' on' : '') + '" type="button" role="switch" aria-checked="' + (t.enabled ? 'true' : 'false') + '" aria-label="' + (t.enabled ? 'Switch off ' : 'Switch on ') + name + '" data-action="toggle-target" data-id="' + id + '"><span class="knob"></span></button>'
            + '</span>'
            + (canCheck && openChecks[t.id] ? '<div class="check-result target-check-result">' + renderCheckResult(openChecks[t.id], { source: 'list', id: t.id }) + '</div>' : '')
            + '</li>';
    }

    function renderTargets() {
        var targets = (state.targets || []).filter(function (t) { return t.type !== 'team'; });
        targetCount.textContent = state.enabledCount + ' on';
        if (!targets.length) {
            targetsList.innerHTML = '<li class="empty-card"><strong>No wake targets yet.</strong>Add one, then press Wake all or text <span class="cmd">wake all</span>.<br><button class="btn primary small" type="button" data-action="add-target">+ Add a wake</button></li>';
            return;
        }
        var html = '';
        targets.forEach(function (t) {
            html += targetRowHtml(t, lastResultFor(t.id));
        });
        targetsList.innerHTML = html;
    }

    function renderTeamReport() {
        var w = state ? state.lastTeamWake : null;
        if (!w) {
            teamReport.innerHTML = '<div class="log-card"><div class="log-empty">No team wake yet. Press <b>Wake team</b> or send <span class="cmd">wake team</span> to your bot. Each AI result will show here.</div></div>';
            return;
        }
        var results = Array.isArray(w.results) ? w.results : [];
        var total = typeof w.total === 'number' ? w.total : results.length;
        var sentCount = typeof w.okCount === 'number' ? w.okCount : results.filter(function (r) { return r.status === 'sent'; }).length;
        var html = '<div class="log-card">'
            + '<div class="log-head"><div><div class="card-kicker">Last team wake</div><div class="log-time">' + escapeHtml(w.time || '') + '<span>' + escapeHtml(sourceLabel(w.source)) + '</span></div></div>'
            + (total > 0 ? '<span class="log-score' + (sentCount === total ? '' : ' partial') + '">' + sentCount + ' sent of ' + total + '</span>' : '')
            + '</div>'
            + '<p class="log-summary">' + escapeHtml(w.summary || '') + '</p>';
        if (results.length) {
            html += '<ul class="log-list">';
            results.forEach(function (r) {
                var status = r.status || (r.ok ? 'sent' : 'failed');
                var cls = status === 'sent' ? 'ok' : status === 'skipped' ? 'skip' : 'fail';
                var icon = status === 'sent' ? ICONS.check : status === 'skipped' ? ICONS.pause : ICONS.cross;
                html += '<li class="log-row' + (status === 'skipped' ? ' is-skipped' : '') + '">'
                    + '<span class="result-icon ' + cls + '">' + icon + '</span>'
                    + '<span class="log-row-copy"><strong>' + escapeHtml(r.name) + '</strong><span>' + escapeHtml(r.message) + '</span></span>'
                    + '</li>';
            });
            html += '</ul>';
        }
        html += '</div>';
        teamReport.innerHTML = html;
    }

    function renderTeam() {
        var targets = (state.targets || []).filter(function (t) { return t.type === 'team'; });
        var count = typeof state.teamCount === 'number' ? state.teamCount : 0;
        teamCount.textContent = count + ' on';
        var notice = '';
        if (state.needsTeamHelper) {
            notice = '<div class="notice warn"><span class="notice-icon">' + ICONS.alert + '</span>'
                + '<span class="notice-copy"><strong>Helper off</strong><span>An AI app has no share-to-chat route. Turn on the Wake Hub helper so Wake Hub can type the words and tap Send.</span></span>'
                + '<button class="btn ghost small" type="button" data-action="open-permission" data-kind="accessibility">Turn on helper</button></div>';
        }
        teamNotice.innerHTML = notice;
        if (!targets.length) {
            teamList.innerHTML = '<li class="empty-card"><strong>No AI team targets yet.</strong>Tap + Presets, then switch on the apps you have and tap Check.<br><button class="btn primary small" type="button" data-action="add-team-presets">+ Add AI presets</button></li>';
        } else {
            var html = '';
            targets.forEach(function (t) {
                html += targetRowHtml(t, lastResultFor(t.id));
            });
            teamList.innerHTML = html;
        }
        renderTeamReport();
        updateTeamButton();
    }

    function updateTeamButton() {
        if (!teamWakeBtn) return;
        var count = state ? (state.teamCount || 0) : 0;
        teamWakeBtn.disabled = teamBusy || wakeBusy || count === 0;
        teamWakeBtn.classList.toggle('is-waking', teamBusy);
        teamWakeBtn.setAttribute('aria-busy', teamBusy ? 'true' : 'false');
        teamWakeBtn.textContent = teamBusy ? 'Waking team…' : count === 0 ? 'Wake team' : 'Wake team · ' + count + ' on';
    }

    function renderWakeLog() {
        var w = state.lastWake;
        if (!w) {
            wakeLog.innerHTML = '<div class="log-card"><div class="log-empty">Nothing woken yet. Press <b>Wake all</b> or send <span class="cmd">wake all</span> to your bot. Each target\'s result will show here.</div></div>';
            return;
        }
        var results = Array.isArray(w.results) ? w.results : [];
        var total = typeof w.total === 'number' ? w.total : results.length;
        var okCount = typeof w.okCount === 'number' ? w.okCount : results.filter(function (r) { return r.ok; }).length;
        var allOk = total > 0 && okCount === total;
        var html = '<div class="log-card">'
            + '<div class="log-head"><div><div class="card-kicker">Last wake</div><div class="log-time">' + escapeHtml(w.time || '') + '<span>' + escapeHtml(sourceLabel(w.source)) + '</span></div></div>'
            + (total > 0 ? '<span class="log-score' + (allOk ? '' : ' partial') + '">' + okCount + ' of ' + total + ' worked</span>' : '')
            + '</div>'
            + '<p class="log-summary">' + escapeHtml(w.summary || '') + '</p>';
        if (results.length) {
            html += '<ul class="log-list">';
            results.forEach(function (r) {
                html += '<li class="log-row">'
                    + '<span class="result-icon ' + (r.ok ? 'ok' : 'fail') + '">' + (r.ok ? ICONS.check : ICONS.cross) + '</span>'
                    + '<span class="log-row-copy"><strong>' + escapeHtml(r.name) + '</strong><span>' + escapeHtml(r.message) + '</span></span>'
                    + '</li>';
            });
            html += '</ul>';
        }
        html += '</div>';
        wakeLog.innerHTML = html;
    }

    function updateWakeButton() {
        if (!wakeBtn) return;
        var count = state ? state.enabledCount : 0;
        wakeBtn.disabled = wakeBusy || teamBusy || count === 0;
        wakeBtn.classList.toggle('is-waking', wakeBusy);
        wakeBtn.setAttribute('aria-busy', wakeBusy ? 'true' : 'false');
        wakeTitle.textContent = wakeBusy ? 'Waking…' : 'Wake all';
        wakeMeta.textContent = wakeBusy
            ? 'Running your list'
            : count === 0 ? 'Add a target first' : count + (count === 1 ? ' target on' : ' targets on');
    }

    // ---------------------------------------------------------------------
    // Waking
    // ---------------------------------------------------------------------

    function startWake() {
        if (wakeBusy || teamBusy || !state || state.enabledCount === 0) return;
        var res;
        try {
            res = JSON.parse(bridge.wakeAll());
        } catch (e) {
            res = { error: 'Could not start the wake.' };
        }
        if (res && res.error) {
            showToast(res.error);
            return;
        }
        wakeStartedAt = state.lastWake ? state.lastWake.at : 0;
        wakeBusy = true;
        updateWakeButton();
        pollWhileWaking(Date.now() + 20000);
    }

    function pollWhileWaking(deadline) {
        refresh(false);
        if (!wakeBusy) return;
        if (Date.now() >= deadline) {
            wakeBusy = false;
            updateWakeButton();
            refresh(true);
            showToast('Still waiting. Check the last wake report.');
            return;
        }
        setTimeout(function () { pollWhileWaking(deadline); }, 250);
    }

    function finishWake() {
        wakeBusy = false;
        updateWakeButton();
        updateTeamButton();
        if (navigator.vibrate) {
            try { navigator.vibrate(20); } catch (e) { /* not available */ }
        }
        if (state && state.lastWake && state.lastWake.summary) showToast(state.lastWake.summary);
    }

    function startTeamWake() {
        if (teamBusy || wakeBusy || !state || (state.teamCount || 0) === 0) return;
        var res;
        try {
            res = JSON.parse(bridge.wakeTeam());
        } catch (e) {
            res = { error: 'Could not start the team wake.' };
        }
        if (res && res.error) {
            showToast(res.error);
            return;
        }
        teamStartedAt = state.lastTeamWake ? state.lastTeamWake.at : 0;
        teamBusy = true;
        updateWakeButton();
        updateTeamButton();
        pollWhileTeamWaking(Date.now() + 300000);
    }

    function pollWhileTeamWaking(deadline) {
        refresh(false);
        if (!teamBusy) return;
        if (Date.now() >= deadline) {
            teamBusy = false;
            updateWakeButton();
            updateTeamButton();
            refresh(true);
            showToast('Team wake is still running. Check the team report when it ends.');
            return;
        }
        setTimeout(function () { pollWhileTeamWaking(deadline); }, 300);
    }

    function finishTeamWake() {
        teamBusy = false;
        updateWakeButton();
        updateTeamButton();
        refresh(true);
        if (navigator.vibrate) {
            try { navigator.vibrate(20); } catch (e) { /* not available */ }
        }
        if (state && state.lastTeamWake && state.lastTeamWake.summary) showToast(state.lastTeamWake.summary);
    }

    // ---------------------------------------------------------------------
    // Modals and settings
    // ---------------------------------------------------------------------

    function openModal(id) {
        closeModal(false);
        lastFocus = document.activeElement;
        activeModal = id;
        var el = $(id);
        el.hidden = false;
        if (toastEl) toastEl.classList.remove('show');
        document.body.classList.add('modal-open');
        return el;
    }

    function closeModal(restoreFocus) {
        if (!activeModal) return;
        var el = $(activeModal);
        el.hidden = true;
        activeModal = null;
        document.body.classList.remove('modal-open');
        resetDeleteButton();
        if (restoreFocus !== false) {
            if (lastFocus && document.contains(lastFocus) && typeof lastFocus.focus === 'function') {
                lastFocus.focus();
            } else if (settingsBtn) {
                settingsBtn.focus();
            }
        }
    }

    function setSettingsError(message) {
        if (!message) {
            settingsError.hidden = true;
            settingsError.textContent = '';
            return;
        }
        settingsError.textContent = message;
        settingsError.hidden = false;
    }

    function setTargetError(message) {
        if (!message) {
            targetError.hidden = true;
            targetError.textContent = '';
            return;
        }
        targetError.textContent = message;
        targetError.hidden = false;
    }

    function openSettings(focusToken) {
        var el = openModal('settingsModal');
        setSettingsError('');
        tokenInput.value = '';
        renderSettingsDynamic();
        setTimeout(function () {
            if (!activeModal) return;
            if (focusToken || (state && !state.tokenSet)) tokenInput.focus();
            else closeSettingsBtn.focus();
        }, 80);
        return el;
    }

    function renderSettingsDynamic() {
        if (!state) return;
        var on = !!(state.enabled && state.tokenSet);
        listenerSwitch.classList.toggle('on', on);
        listenerSwitch.setAttribute('aria-checked', on ? 'true' : 'false');
        if (!state.tokenSet) {
            listenerSub.textContent = 'Add a token to switch it on';
        } else if (!state.enabled) {
            listenerSub.textContent = 'Off — texts are ignored';
        } else if (state.status === 'listening') {
            listenerSub.textContent = state.linked ? 'Listening for your texts' : 'Listening — chat not linked yet';
        } else if (state.status === 'waiting') {
            listenerSub.textContent = 'Waiting for your first wake text';
        } else if (state.status === 'starting') {
            listenerSub.textContent = 'Starting the connection…';
        } else if (state.status === 'offline') {
            listenerSub.textContent = 'Offline — retrying';
        } else if (state.status === 'error') {
            listenerSub.textContent = 'Needs attention';
        } else if (state.status === 'paused') {
            listenerSub.textContent = 'Off — texts are ignored';
        } else {
            listenerSub.textContent = 'Checking…';
        }
        tokenHelp.textContent = state.tokenSet
            ? 'Saved token: ' + (state.tokenHint || '••••') + '. Paste a new token to replace it.'
            : 'The token is stored only on this phone. It is used only to talk to api.telegram.org.';
        var hasBot = !!state.botUsername;
        botLine.hidden = !hasBot;
        if (hasBot) botNameSettings.textContent = '@' + state.botUsername;
        chatActions.hidden = !state.linked;
    }

    function updateHelperBlock() {
        if (!helperBlock) return;
        var type = typeSelect.value;
        var isFreebuff = type === 'freebuff';
        var isTeam = type === 'team';
        helperBlock.hidden = !(isFreebuff || isTeam);
        if (!(isFreebuff || isTeam)) return;
        var on = !!(state && state.permissions && state.permissions.accessibility);
        if (isFreebuff) {
            helperHelp.textContent = on
                ? 'Freebuff helper is on. Wake words go into the Freebuff message box and get sent.'
                : 'Freebuff helper is off. Turn it on in Settings > Accessibility so Wake Hub can type the words and tap Send.';
        } else {
            helperHelp.textContent = on
                ? 'Wake Hub helper is on. Apps with no share-to-chat route get the words typed and Send tapped.'
                : 'Wake Hub helper is off. Turn it on in Settings > Accessibility so Wake Hub can type and tap Send in apps with no share route.';
        }
        helperBtn.hidden = on;
    }

    function syncEditorFields() {
        var spec = FIELD_SPECS[typeSelect.value] || FIELD_SPECS.gitsync;
        valueLabel.textContent = spec.valueLabel;
        valueInput.placeholder = spec.placeholder;
        valueHelp.textContent = spec.help;
        valueInput.inputMode = spec.inputmode || 'text';
        extraWrap.hidden = !spec.extra;
        var canCheck = typeSelect.value === 'open' || typeSelect.value === 'freebuff' || typeSelect.value === 'team';
        if (openCheckWrap) openCheckWrap.hidden = !canCheck;
        if (!canCheck) setEditorCheck(null);
        if (spec.extra) {
            extraLabel.textContent = spec.extraLabel;
            extraInput.placeholder = spec.extraPlaceholder;
            extraHelp.textContent = spec.extraHelp;
        }
        updateHelperBlock();
    }

    function updateFormEnabledSwitch() {
        formEnabledSwitch.classList.toggle('on', formEnabled);
        formEnabledSwitch.setAttribute('aria-checked', formEnabled ? 'true' : 'false');
    }

    function resetDeleteButton() {
        deleteArmed = false;
        clearTimeout(deleteTimer);
        deleteTargetBtn.classList.remove('is-confirm');
        deleteTargetBtn.textContent = 'Delete';
    }

    function openTargetEditor(id) {
        if (!state) return;
        var existing = null;
        if (id) {
            for (var i = 0; i < state.targets.length; i++) {
                if (state.targets[i].id === id) { existing = state.targets[i]; break; }
            }
            if (!existing) return;
        }
        var el = openModal('targetModal');
        editingId = existing ? existing.id : null;
        var firstTarget = state.targets.find(function (t) { return t.id === 'phone-notification'; }) || state.targets[0] || null;
        targetModalTitle.textContent = existing ? 'Edit wake' : 'Add a wake';
        nameInput.value = existing ? existing.name : '';
        typeSelect.value = existing ? existing.type : 'gitsync';
        if (!TYPE_LABELS[typeSelect.value]) typeSelect.value = 'notify';
        valueInput.value = existing ? (existing.value || '') : '';
        extraInput.value = existing ? (existing.extra || '') : '';
        formEnabled = existing ? !!existing.enabled : true;
        deleteTargetBtn.hidden = !existing;
        resetDeleteButton();
        setTargetError('');
        setEditorCheck(null);
        syncEditorFields();
        updateFormEnabledSwitch();
        setTimeout(function () {
            if (activeModal === 'targetModal') nameInput.focus();
        }, 80);
        // firstTarget is only used to keep a stable read of the list above.
        void firstTarget;
        return el;
    }

    function submitTarget(event) {
        if (event) event.preventDefault();
        if (!state) return;
        var type = typeSelect.value;
        var spec = FIELD_SPECS[type] || { extra: false };
        var draft = {
            id: editingId || makeId(),
            name: nameInput.value.trim(),
            type: type,
            value: valueInput.value.trim(),
            extra: spec.extra ? extraInput.value.trim() : '',
            enabled: formEnabled
        };
        var problem = validateTargetDraft(draft);
        if (problem) {
            setTargetError(problem);
            return;
        }
        var list = state.targets.map(cleanTarget);
        if (editingId) {
            var found = false;
            for (var i = 0; i < list.length; i++) {
                if (list[i].id === editingId) { list[i] = draft; found = true; break; }
            }
            if (!found) list.push(draft);
        } else {
            if (list.length >= 20) {
                setTargetError('Keep the list to 20 targets or fewer.');
                return;
            }
            list.push(draft);
        }
        var wasEditing = !!editingId;
        var res = saveTargetsList(list, setTargetError);
        if (res) {
            delete openChecks[draft.id];
            closeModal();
            showToast(wasEditing ? 'Wake updated.' : 'Wake added.');
        }
    }

    function toggleTarget(id) {
        if (!state) return;
        var changed = false;
        var name = '';
        var nextEnabled = false;
        var list = state.targets.map(function (t) {
            var copy = cleanTarget(t);
            if (copy.id === id) {
                copy.enabled = !copy.enabled;
                changed = true;
                name = copy.name;
                nextEnabled = copy.enabled;
            }
            return copy;
        });
        if (!changed) return;
        var res = saveTargetsList(list, null);
        if (res) showToast(name + (nextEnabled ? ' is on.' : ' is off.'));
    }

    function deleteEditingTarget() {
        if (!state || !editingId) return;
        if (!deleteArmed) {
            deleteArmed = true;
            deleteTargetBtn.classList.add('is-confirm');
            deleteTargetBtn.textContent = 'Tap again to delete';
            clearTimeout(deleteTimer);
            deleteTimer = setTimeout(resetDeleteButton, 3200);
            return;
        }
        var list = state.targets.filter(function (t) { return t.id !== editingId; }).map(cleanTarget);
        var res = saveTargetsList(list, setTargetError);
        if (res) {
            delete openChecks[editingId];
            closeModal();
            showToast('Wake removed.');
        }
    }

    // ---------------------------------------------------------------------
    // Events
    // ---------------------------------------------------------------------

    document.addEventListener('click', function (event) {
        var target = event.target;
        if (!target || !target.closest) return;

        var closer = target.closest('[data-close]');
        if (closer) {
            closeModal();
            return;
        }

        var el = target.closest('[data-action]');
        if (!el) return;
        var action = el.getAttribute('data-action');

        if (action === 'settings') {
            openSettings(false);
        } else if (action === 'edit-token') {
            if (activeModal === 'settingsModal') {
                setSettingsError('');
                tokenInput.focus();
            } else {
                if (activeModal) closeModal(false);
                openSettings(true);
            }
        } else if (action === 'add-target') {
            openTargetEditor(null);
        } else if (action === 'add-team-presets') {
            if (!state) return;
            if (state.preview) {
                callState('addTeamPresets', undefined, 'AI team presets added.');
                return;
            }
            var havePreset = {};
            (state.targets || []).forEach(function (t) { havePreset[t.id] = true; });
            var missingPreset = TEAM_PRESET_IDS.some(function (id) { return !havePreset[id]; });
            if (!missingPreset) {
                showToast('AI team presets are already in the list.');
                return;
            }
            callState('addTeamPresets', undefined, 'AI team presets added. Switch on the apps you have.');
        } else if (action === 'edit-target') {
            openTargetEditor(el.getAttribute('data-id'));
        } else if (action === 'toggle-target') {
            toggleTarget(el.getAttribute('data-id'));
        } else if (action === 'check-open') {
            var source = el.getAttribute('data-source') || 'list';
            if (source === 'editor') {
                runOpenCheck('editor', null, valueInput.value);
            } else if (state) {
                var checkId = el.getAttribute('data-id');
                var found = null;
                for (var ci = 0; ci < state.targets.length; ci++) {
                    if (state.targets[ci].id === checkId) { found = state.targets[ci]; break; }
                }
                if (found) runOpenCheck('list', checkId, found.value);
            }
        } else if (action === 'use-package') {
            if (!state) return;
            var usePkg = el.getAttribute('data-pkg') || '';
            if (!PACKAGE_RE.test(usePkg)) return;
            var useSource = el.getAttribute('data-source') || 'editor';
            if (useSource === 'editor') {
                valueInput.value = usePkg;
                setTargetError('');
                setEditorCheck(null);
                showToast('Package filled in: ' + usePkg);
            } else {
                var useId = el.getAttribute('data-id');
                var useList = state.targets.map(function (t) {
                    var copy = cleanTarget(t);
                    if (copy.id === useId) copy.value = usePkg;
                    return copy;
                });
                var useRes = saveTargetsList(useList, null);
                if (useRes) {
                    delete openChecks[useId];
                    runOpenCheck('list', useId, usePkg);
                    showToast('Package changed to ' + usePkg + '.');
                }
            }
        } else if (action === 'open-bot') {
            if (!state) return;
            if (state.preview) {
                showToast('Preview: this would open @' + (state.botUsername || 'your bot') + ' in Telegram.');
            } else {
                try { bridge.openBot(); } catch (e) { /* ignore */ }
            }
        } else if (action === 'open-permission') {
            var kind = el.getAttribute('data-kind') || '';
            if (!state) return;
            try {
                var raw = bridge.openPermission(kind);
                if (state.preview) {
                    var res = JSON.parse(raw);
                    if (res && !res.error) applyState(res, true);
                }
            } catch (e) {
                showToast('Could not open that phone setting.');
            }
        } else if (action === 'retry-listener') {
            callState('retryListener', undefined, 'Trying Telegram again…');
        } else if (action === 'enable-listener') {
            callState('setEnabled', true, 'Listener on.');
        } else if (action === 'reset-chat') {
            setSettingsError('');
            var reset = callState('resetChat', undefined, 'Chat link cleared. Send "wake all" to your bot again.');
            if (reset) renderSettingsDynamic();
        }
    });

    wakeBtn.addEventListener('click', startWake);
    if (teamWakeBtn) teamWakeBtn.addEventListener('click', startTeamWake);

    settingsModal.addEventListener('click', function (event) {
        if (event.target === settingsModal) closeModal();
    });
    targetModal.addEventListener('click', function (event) {
        if (event.target === targetModal) closeModal();
    });

    listenerSwitch.addEventListener('click', function () {
        if (!state) return;
        if (!state.tokenSet) {
            setSettingsError('Add a bot token first.');
            return;
        }
        setSettingsError('');
        callState('setEnabled', !state.enabled, state.enabled ? 'Listener paused.' : 'Listener on.');
    });

    tokenInput.addEventListener('input', function () { setSettingsError(''); });

    $('tokenForm').addEventListener('submit', function (event) {
        event.preventDefault();
        var token = tokenInput.value.trim();
        if (!token) {
            setSettingsError('Paste the bot token first.');
            tokenInput.focus();
            return;
        }
        if (!TOKEN_RE.test(token)) {
            setSettingsError('That does not look like a Telegram bot token. Copy the whole token from BotFather, for example 123456789:AA...');
            return;
        }
        var res;
        try {
            res = JSON.parse(bridge.saveToken(token));
        } catch (e) {
            res = { error: 'Could not save the token.' };
        }
        if (res && res.error) {
            setSettingsError(res.error);
            return;
        }
        tokenInput.value = '';
        applyState(res, true);
        closeModal();
        showToast('Token saved. Connecting to Telegram…');
    });

    typeSelect.addEventListener('change', function () {
        if (typeSelect.value === 'freebuff' && !PACKAGE_RE.test(valueInput.value.trim())) {
            valueInput.value = 'com.freebuff.app';
        }
        if (typeSelect.value === 'team' && !PACKAGE_RE.test(valueInput.value.trim())) {
            valueInput.value = '';
        }
        if (typeSelect.value === 'team' && !extraInput.value.trim()) {
            extraInput.value = 'team';
        }
        syncEditorFields();
        setTargetError('');
    });

    formEnabledSwitch.addEventListener('click', function () {
        formEnabled = !formEnabled;
        updateFormEnabledSwitch();
    });

    valueInput.addEventListener('input', function () {
        setTargetError('');
        if (typeSelect.value === 'open' || typeSelect.value === 'freebuff' || typeSelect.value === 'team') setEditorCheck(null);
    });
    nameInput.addEventListener('input', function () { setTargetError(''); });
    extraInput.addEventListener('input', function () { setTargetError(''); });

    $('targetForm').addEventListener('submit', submitTarget);
    deleteTargetBtn.addEventListener('click', deleteEditingTarget);

    document.addEventListener('keydown', function (event) {
        if (event.key === 'Escape' && activeModal) {
            closeModal();
        }
    });

    document.addEventListener('visibilitychange', function () {
        if (!document.hidden) refresh(true);
    });

    window.WakeHubRefresh = function () {
        refresh(true);
    };

    // First read, then poll gently while the screen is in front.
    refresh(true);
    if (!state) {
        statusLabel.textContent = 'Unavailable';
        heroCopy.textContent = 'Wake Hub could not read the phone state. Close and open the app again.';
    }
    pollTimer = setInterval(function () {
        if (document.hidden) return;
        if (!wakeBusy && !teamBusy) refresh(false);
    }, 1500);
    void pollTimer;
})();
