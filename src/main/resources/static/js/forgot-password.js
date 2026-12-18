const form = document.getElementById('forgot-form');
const messageBox = document.getElementById('message');

function showMessage(text, type) {
    messageBox.innerHTML = '';
    const alert = document.createElement('div');
    alert.className = 'alert alert-' + type;
    alert.textContent = text;
    messageBox.appendChild(alert);
}

form.addEventListener('submit', async (event) => {
    event.preventDefault();
    const button = form.querySelector('button[type="submit"]');
    button.disabled = true;
    try {
        const data = await API.request('/api/auth/forgot-password', {
            method: 'POST',
            body: { email: document.getElementById('forgot-email').value.trim() }
        });
        showMessage(data.message + ' Check your spam folder too.', 'success');
    } catch (error) {
        showMessage(error.message, 'danger');
    } finally {
        button.disabled = false;
    }
});