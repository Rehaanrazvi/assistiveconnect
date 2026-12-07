// Guard: admins only
const user = API.getUser();
if (!API.getToken() || !user) {
    window.location.href = 'index.html';
} else if (user.role === 'USER') {
    window.location.href = 'dashboard.html';
} else if (user.role === 'CAREGIVER') {
    window.location.href = 'caregiver.html';
}

document.getElementById('welcome').textContent = 'Admin: ' + user.name;
document.getElementById('role-line').textContent = 'Signed in as ' + user.role;

document.getElementById('logout-btn').addEventListener('click', () => {
    A11Y.clear();
    API.clearSession();
    window.location.href = 'index.html';
});

const messageBox = document.getElementById('message');
const userList = document.getElementById('user-list');

function showMessage(text, type) {
    messageBox.innerHTML = '';
    const alert = document.createElement('div');
    alert.className = 'alert alert-' + type;
    alert.textContent = text;
    messageBox.appendChild(alert);
}

async function loadUsers() {
    try {
        const users = await API.request('/api/admin/users');
        userList.innerHTML = '';
        users.forEach((u) => userList.appendChild(buildUserItem(u)));
    } catch (error) {
        showMessage(error.message, 'danger');
    }
}

function buildUserItem(u) {
    const li = document.createElement('li');
    li.className = 'list-group-item';

    const name = document.createElement('strong');
    name.textContent = u.name;
    const email = document.createElement('div');
    email.className = 'small text-muted';
    email.textContent = u.email;
    li.appendChild(name);
    li.appendChild(email);

    // The backend refuses to let an admin change their own role, so show text for that row
    if (u.email === user.email) {
        const self = document.createElement('div');
        self.className = 'small mt-1';
        self.textContent = 'Role: ' + u.role + ' (you)';
        li.appendChild(self);
        return li;
    }

    const row = document.createElement('div');
    row.className = 'input-group input-group-sm mt-2';

    const select = document.createElement('select');
    select.className = 'form-select';
    select.setAttribute('aria-label', 'Role for ' + u.name);
    ['USER', 'CAREGIVER', 'ADMIN'].forEach((role) => {
        const opt = document.createElement('option');
        opt.value = role;
        opt.textContent = role;
        if (role === u.role) opt.selected = true;
        select.appendChild(opt);
    });

    const save = document.createElement('button');
    save.type = 'button';
    save.className = 'btn btn-primary';
    save.textContent = 'Change role';
    save.addEventListener('click', async () => {
        if (select.value === u.role) {
            showMessage('That is already ' + u.name + "'s role.", 'warning');
            return;
        }
        if (!confirm('Change ' + u.name + ' to ' + select.value + '?')) return;
        try {
            await API.request('/api/admin/users/' + u.id + '/role', {
                method: 'PATCH',
                body: { role: select.value }
            });
            showMessage(u.name + ' is now ' + select.value + '.', 'success');
            loadUsers();
        } catch (error) {
            showMessage(error.message, 'danger');
        }
    });

    row.appendChild(select);
    row.appendChild(save);
    li.appendChild(row);
    return li;
}

loadUsers();