// Shows a "verify your email" banner on any page that has <div id="verify-banner"></div>
const VERIFY_BANNER = {
    box: document.getElementById('verify-banner'),

    async refresh() {
        if (!this.box) return;
        try {
            const me = await API.request('/api/users/me');
            this.render(!me.emailVerified);
        } catch (e) {
            // ignore: the page's own requests already report login problems
        }
    },

    render(show) {
        this.box.innerHTML = '';
        if (!show) return;

        const alert = document.createElement('div');
        alert.className = 'alert alert-warning mb-0';

        const text = document.createElement('div');
        text.textContent = 'Please verify your email. We sent you a link, so check your spam folder too.';

        const status = document.createElement('div');
        status.className = 'small mt-2';
        status.setAttribute('role', 'status');

        const button = document.createElement('button');
        button.type = 'button';
        button.className = 'btn btn-sm btn-outline-dark mt-2';
        button.textContent = 'Resend email';
        button.addEventListener('click', async () => {
            button.disabled = true;
            try {
                await API.request('/api/users/me/resend-verification', { method: 'POST' });
                status.textContent = 'A new link was sent. Older links no longer work.';
            } catch (error) {
                status.textContent = error.message;
            } finally {
                button.disabled = false;
            }
        });

        alert.append(text, button, status);
        this.box.appendChild(alert);
    }
};

VERIFY_BANNER.refresh();

// If you verified in another tab, check again when you come back to this one
document.addEventListener('visibilitychange', () => {
    if (document.visibilityState === 'visible') VERIFY_BANNER.refresh();
});