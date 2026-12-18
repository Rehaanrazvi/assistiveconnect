const token = new URLSearchParams(window.location.search).get('token');
const form = document.getElementById('reset-form');
const messageBox = document.getElementById('message');

// Take the token out of the address bar so it is not left on screen or in shared screenshots
if (token) {
    history.replaceState(null, '', window.location.pathname);
}

function showMessage(text, type) {
    messageBox.innerHTML = '';
    const alert = document.createElement('div');
    alert.className = 'alert alert-' + type;
    alert.textContent = text;
    messageBox.appendChild(alert);
}

if (!token) {
    form.classList.add('d-none');
    showMessage('This link is incomplete. Open it again from your email, or ask for a new one.', 'danger');
}

form.addEventListener('submit', async (event) => {
    event.preventDefault();
    const password = document.getElementById('new-password').value;
    if (password !== document.getElementById('confirm-password').value) {
        showMessage('The two passwords do not match.', 'danger');
        return;
    }
    const button = form.querySelector('button[type="submit"]');
    button.disabled = true;
    try {
        await API.request('/api/auth/reset-password', {
            method: 'POST',
            body: { token: token, newPassword: password }
        });
        form.classList.add('d-none');
        document.getElementById('signin-link').textContent = 'Sign in';
        showMessage('Your password was changed. You can sign in with it now.', 'success');
    } catch (error) {
        showMessage(error.message, 'danger');
        button.disabled = false;
    }
});