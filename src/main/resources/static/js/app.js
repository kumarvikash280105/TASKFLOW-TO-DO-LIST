window.TaskFlow = window.TaskFlow || {};

(function (TF) {
    let currentView = 'dashboard';
    let currentUser = null;
    let badgePollId = null;

    const VIEW_TITLES = {
        dashboard: 'Dashboard',
        tasks: 'My Tasks',
        today: "Today's Tasks",
        upcoming: 'Upcoming Tasks',
        completed: 'Completed Tasks',
        categories: 'Categories',
        calendar: 'Calendar',
        notes: 'Personal Notes',
        analytics: 'Analytics',
        goals: 'Daily Goals',
        pomodoro: 'Pomodoro Timer',
        stopwatch: 'Stopwatch',
        notifications: 'Notifications',
        profile: 'My Profile',
        settings: 'Settings'
    };

    function applyTheme(theme) {
        const mode = (theme === 'DARK' || theme === 'dark') ? 'dark' : 'light';
        document.documentElement.setAttribute('data-bs-theme', mode);
        const icon = document.getElementById('themeToggleIcon');
        if (icon) {
            icon.className = mode === 'dark' ? 'bi bi-sun' : 'bi bi-moon-stars';
        }
    }

    function updateUserSidebar(user) {
        currentUser = user;
        document.getElementById('sidebarUserName').textContent = user.fullName || user.username;
        document.getElementById('sidebarUserEmail').textContent = user.email;
        document.getElementById('sidebarAvatar').textContent = (user.fullName || user.username || 'U').charAt(0).toUpperCase();
    }

    async function refreshBadgeCounts() {
        try {
            const res = await TF.api.get('/api/notifications/unread-count', { skipAuthRedirect: true });
            const count = res.count || 0;
            ['sidebarNotifBadge', 'topbarNotifDot'].forEach(id => {
                const el = document.getElementById(id);
                if (!el) return;
                el.textContent = count > 99 ? '99+' : String(count);
                el.classList.toggle('d-none', count === 0);
            });
        } catch (_) {
        }
    }

    function setDesktopSidebarHidden(hidden) {
        const shell = document.getElementById('appShell');
        shell.classList.toggle('tf-sidebar-hidden', hidden);
        localStorage.setItem('tf_sidebar_hidden', hidden ? '1' : '0');
        const toggleIcon = document.querySelector('#sidebarToggleBtn i');
        if (toggleIcon) {
            toggleIcon.className = hidden ? 'bi bi-layout-sidebar-inset' : 'bi bi-layout-sidebar';
        }
    }

    function toggleSidebar() {
        const isMobile = window.innerWidth < 992;
        if (isMobile) {
            const sb = document.getElementById('sidebar');
            const open = !sb.classList.contains('show');
            sb.classList.toggle('show', open);
            document.getElementById('sidebarBackdrop').classList.toggle('d-none', !open);
        } else {
            const shell = document.getElementById('appShell');
            setDesktopSidebarHidden(!shell.classList.contains('tf-sidebar-hidden'));
        }
    }

    function closeMobileSidebar() {
        document.getElementById('sidebar').classList.remove('show');
        document.getElementById('sidebarBackdrop').classList.add('d-none');
    }

    async function navigateTo(view, opts = {}) {
        currentView = view;
        document.getElementById('pageTitle').textContent = VIEW_TITLES[view] || 'TaskFlow';
        document.querySelectorAll('.tf-nav-item[data-nav]').forEach(btn => {
            btn.classList.toggle('active', btn.dataset.nav === view);
        });
        closeMobileSidebar();

        try {
            switch (view) {
                case 'dashboard': await TF.views.renderDashboard(); break;
                case 'tasks': await TF.tasks.renderTasksView('tasks', opts); break;
                case 'today': await TF.tasks.renderTasksView('today', opts); break;
                case 'upcoming': await TF.tasks.renderTasksView('upcoming', opts); break;
                case 'completed': await TF.tasks.renderTasksView('completed', opts); break;
                case 'categories': await TF.views.renderCategories(); break;
                case 'calendar': await TF.views.renderCalendar(); break;
                case 'notes': await TF.views.renderNotes(); break;
                case 'analytics': await TF.views.renderAnalytics(); break;
                case 'goals': await TF.views.renderDailyGoals(); break;
                case 'pomodoro': await TF.views.renderPomodoro(); break;
                case 'stopwatch': await TF.views.renderStopwatch(); break;
                case 'notifications': await TF.views.renderNotifications(); break;
                case 'profile': await TF.views.renderProfile(); break;
                case 'settings': await TF.views.renderSettings(); break;
                default: await TF.views.renderDashboard();
            }
        } catch (err) {
            TF.toast(err.message, 'danger');
        }
    }

    async function enterApp(user) {
        updateUserSidebar(user);
        document.getElementById('authScreen').classList.add('d-none');
        document.getElementById('appShell').classList.remove('d-none');

        let startView = 'dashboard';
        try {
            const pref = await TF.api.get('/api/profile/preferences');
            applyTheme(pref.theme);
            if (pref.defaultView && VIEW_TITLES[pref.defaultView]) {
                startView = pref.defaultView;
            }
        } catch (_) {
            applyTheme('LIGHT');
        }

        await refreshBadgeCounts();
        clearInterval(badgePollId);
        badgePollId = setInterval(refreshBadgeCounts, 30000);
        await navigateTo(startView);
    }

    function onSessionExpired() {
        currentUser = null;
        clearInterval(badgePollId);
        document.getElementById('appShell').classList.add('d-none');
        document.getElementById('authScreen').classList.remove('d-none');
    }

    async function bootstrapApp() {
        TF.auth.initAuth();
        TF.tasks.initTaskForm();
        TF.views.initSharedModals();

        document.querySelectorAll('[data-nav]').forEach(el => {
            el.addEventListener('click', (e) => {
                e.preventDefault();
                navigateTo(el.dataset.nav, { resetStatus: el.dataset.nav === 'tasks' });
            });
        });

        document.getElementById('quickAddTaskBtn').addEventListener('click', () => TF.tasks.openTaskModal());
        document.getElementById('topbarNotifBtn').addEventListener('click', () => navigateTo('notifications'));

        document.getElementById('sidebarToggleBtn').addEventListener('click', toggleSidebar);
        document.getElementById('sidebarCloseBtn').addEventListener('click', closeMobileSidebar);
        document.getElementById('sidebarBackdrop').addEventListener('click', closeMobileSidebar);

        if (localStorage.getItem('tf_sidebar_hidden') === '1') {
            setDesktopSidebarHidden(true);
        }

        document.addEventListener('keydown', (e) => {
            if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'b') {
                const shell = document.getElementById('appShell');
                if (shell && !shell.classList.contains('d-none')) {
                    e.preventDefault();
                    toggleSidebar();
                }
            }
        });

        document.getElementById('themeToggleBtn').addEventListener('click', async () => {
            const isDark = document.documentElement.getAttribute('data-bs-theme') === 'dark';
            const nextTheme = isDark ? 'LIGHT' : 'DARK';
            applyTheme(nextTheme);
            if (currentUser) {
                try {
                    const pref = await TF.api.get('/api/profile/preferences');
                    pref.theme = nextTheme;
                    await TF.api.put('/api/profile/preferences', pref);
                } catch (_) {
                }
            }
        });

        try {
            await TF.api.get('/api/auth/csrf', { skipAuthRedirect: true });
            const session = await TF.api.get('/api/auth/session', { skipAuthRedirect: true });
            if (session && session.authenticated && session.user) {
                await enterApp(session.user);
            } else {
                onSessionExpired();
            }
        } catch (_) {
            onSessionExpired();
        }
    }

    TF.applyTheme = applyTheme;
    TF.updateUserSidebar = updateUserSidebar;
    TF.refreshBadgeCounts = refreshBadgeCounts;
    TF.navigateTo = navigateTo;
    TF.refreshActiveView = () => navigateTo(currentView);
    TF.getCurrentView = () => currentView;
    TF.getCurrentUser = () => currentUser;
    TF.enterApp = enterApp;
    TF.onSessionExpired = onSessionExpired;

    document.addEventListener('DOMContentLoaded', bootstrapApp);
})(window.TaskFlow);
