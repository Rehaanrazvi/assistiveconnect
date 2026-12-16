const token = new URLSearchParams(window.location.search).get('token');
const button = document.getElementById('verify-btn');
const messageBox = document.getElementById('message');

function showMessage(text, type) {
    messageBox.innerHTML = '';
    const alert = document.createElement('div');
    alert.className = 'alert alert-' + type;
    alert.textContent = text;
    messageBox.appendChild(alert);
}

if (!token) {
    button.disabled = true;
    showMessage('This link is incomplete. Open it again from your email.', 'danger');
}

button.addEventListener('click', async () => {
    button.disabled = true;
    try {
        await API.request('/api/auth/verify-email', { method: 'POST', body: { token: token } });
        button.classList.add('d-none');
        showMessage('Email verified. You can sign in now.', 'success');
    } catch (error) {
        showMessage(error.message, 'danger');
        button.disabled = false;
    }
});