window.TaskFlow = window.TaskFlow || {};

(function (TF) {
    function switchAuthForm(target) {
        const map = {
            login: 'loginForm',
            register: 'registerForm',
            forgot: 'forgotForm',
            reset: 'resetForm'
        };
        Object.values(map).forEach(id => document.getElementById(id).classList.add('d-none'));
        document.getElementById(map[target] || 'loginForm').classList.remove('d-none');
    }

    function initAuth() {
        document.querySelectorAll('[data-auth-switch]').forEach(link => {
            link.addEventListener('click', (e) => {
                e.preventDefault();
                switchAuthForm(link.dataset.authSwitch);
            });
        });

        const params = new URLSearchParams(window.location.search);
        const token = params.get('resetToken');
        if (token) {
            document.getElementById('resetToken').value = token;
            switchAuthForm('reset');
        }

        document.getElementById('loginForm').addEventListener('submit', async (e) => {
            e.preventDefault();
            try {
                const res = await TF.api.post('/api/auth/login', {
                    usernameOrEmail: document.getElementById('loginUsername').value.trim(),
                    password: document.getElementById('loginPassword').value
                }, { skipAuthRedirect: true });
                TF.toast('Signed in successfully!');
                await TF.enterApp(res.user);
            } catch (err) {
                TF.toast(err.message, 'danger');
            }
        });

        document.getElementById('registerForm').addEventListener('submit', async (e) => {
            e.preventDefault();
            try {
                const tz = Intl.DateTimeFormat().resolvedOptions().timeZone || 'UTC';
                await TF.api.post('/api/auth/register', {
                    fullName: document.getElementById('regFullName').value.trim(),
                    username: document.getElementById('regUsername').value.trim(),
                    email: document.getElementById('regEmail').value.trim(),
                    password: document.getElementById('regPassword').value,
                    timezone: tz
                }, { skipAuthRedirect: true });
                TF.toast('Account created! Please sign in.');
                document.getElementById('loginUsername').value = document.getElementById('regUsername').value.trim();
                e.target.reset();
                switchAuthForm('login');
            } catch (err) {
                TF.toast(err.message, 'danger');
            }
        });

        document.getElementById('forgotForm').addEventListener('submit', async (e) => {
            e.preventDefault();
            try {
                const res = await TF.api.post('/api/auth/forgot-password', {
                    email: document.getElementById('forgotEmail').value.trim()
                }, { skipAuthRedirect: true });
                TF.toast(res.message, 'info');
                switchAuthForm('reset');
            } catch (err) {
                TF.toast(err.message, 'danger');
            }
        });

        document.getElementById('resetForm').addEventListener('submit', async (e) => {
            e.preventDefault();
            try {
                const res = await TF.api.post('/api/auth/reset-password', {
                    token: document.getElementById('resetToken').value.trim(),
                    newPassword: document.getElementById('resetNewPassword').value
                }, { skipAuthRedirect: true });
                TF.toast(res.message);
                window.history.replaceState({}, document.title, '/');
                e.target.reset();
                switchAuthForm('login');
            } catch (err) {
                TF.toast(err.message, 'danger');
            }
        });

        document.getElementById('logoutBtn').addEventListener('click', async () => {
            try {
                await TF.api.post('/api/auth/logout', {}, { skipAuthRedirect: true });
            } catch (_) {
            }
            TF.onSessionExpired();
            TF.toast('Logged out.', 'info');
        });
    }

    TF.auth = { initAuth, switchAuthForm };
})(window.TaskFlow);
