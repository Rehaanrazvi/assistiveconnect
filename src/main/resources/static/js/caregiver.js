// Guard: only caregivers and admins belong here
const user = API.getUser();
if (!API.getToken() || !user) {
    window.location.href = 'index.html';
} else if (user.role === 'USER') {
    window.location.href = 'dashboard.html';
} else if (user.role === 'ADMIN') {
    window.location.href = 'admin.html';
}
document.getElementById('welcome').textContent = 'Welcome, ' + user.name;
document.getElementById('role-line').textContent = 'Signed in as ' + user.role;

document.getElementById('logout-btn').addEventListener('click', () => {
    A11Y.clear();
    API.clearSession();
    window.location.href = 'index.html';
});

const messageBox = document.getElementById('message');
const pendingList = document.getElementById('pending-list');

function showMessage(text, type) {
    messageBox.innerHTML = '';
    const alert = document.createElement('div');
    alert.className = 'alert alert-' + type;
    alert.textContent = text;
    messageBox.appendChild(alert);
}

async function loadDashboard() {
    try {
        const d = await API.request('/api/caregiver/requests/dashboard');
        document.getElementById('count-pending').textContent = d.pendingRequests;
        document.getElementById('count-assigned').textContent = d.assigned;
        document.getElementById('count-progress').textContent = d.inProgress;
        document.getElementById('count-completed').textContent = d.completed;
    } catch (error) {
        showMessage(error.message, 'danger');
    }
}

async function loadPending() {
    try {
        const requests = await API.request('/api/caregiver/requests/pending');
        pendingList.innerHTML = '';
        if (requests.length === 0) {
            const empty = document.createElement('li');
            empty.className = 'list-group-item text-muted';
            empty.textContent = 'No pending requests right now.';
            pendingList.appendChild(empty);
            return;
        }
        requests.forEach((r) => pendingList.appendChild(buildPendingItem(r)));
    } catch (error) {
        showMessage(error.message, 'danger');
    }
}
function refreshAll() {
    loadDashboard();
    loadPending();
    loadMyRequests();
}
function buildPendingItem(r) {
    const li = document.createElement('li');
    li.className = 'list-group-item';

    const title = document.createElement('strong');
    title.textContent = r.category + ' - ' + r.requesterName;

    const desc = document.createElement('div');
    desc.className = 'small mt-1';
    desc.textContent = r.description;

    const accept = document.createElement('button');
    accept.type = 'button';
    accept.className = 'btn btn-primary btn-sm mt-2';
    accept.textContent = 'Accept request';
    accept.addEventListener('click', async () => {
        accept.disabled = true;
        try {
            await API.request('/api/caregiver/requests/' + r.id + '/accept', { method: 'POST' });
            showMessage('Request accepted.', 'success');
            refreshAll();
        } catch (error) {
            showMessage(error.message, 'danger');
            accept.disabled = false;
        }
    });

    li.appendChild(title);
    li.appendChild(desc);
    li.appendChild(accept);
    return li;
}

const myList = document.getElementById('my-list');

const STATUS_COLOURS = {
    ASSIGNED: 'info',
    IN_PROGRESS: 'primary',
    COMPLETED: 'success',
    CANCELLED: 'secondary'
};

async function loadMyRequests() {
    try {
        const requests = await API.request('/api/caregiver/requests');
        myList.innerHTML = '';
        if (requests.length === 0) {
            const empty = document.createElement('li');
            empty.className = 'list-group-item text-muted';
            empty.textContent = 'You have not accepted any requests yet.';
            myList.appendChild(empty);
            return;
        }
        requests.forEach((r) => myList.appendChild(buildMyItem(r)));
    } catch (error) {
        showMessage(error.message, 'danger');
    }
}

function buildMyItem(r) {
    const li = document.createElement('li');
    li.className = 'list-group-item';

    const top = document.createElement('div');
    top.className = 'd-flex justify-content-between align-items-center';
    const title = document.createElement('strong');
    title.textContent = r.category + ' - ' + r.requesterName;
    const badge = document.createElement('span');
    badge.className = 'badge text-bg-' + (STATUS_COLOURS[r.status] || 'secondary');
    badge.textContent = r.status.replace('_', ' ');
    top.appendChild(title);
    top.appendChild(badge);

    const desc = document.createElement('div');
    desc.className = 'small mt-1';
    desc.textContent = r.description;

    li.appendChild(top);
    li.appendChild(desc);

    const actions = document.createElement('div');
    actions.className = 'd-flex flex-wrap gap-2 mt-2';
    const details = document.createElement('div');   // filled when "Requester details" is clicked
    details.className = 'small mt-2';

    if (r.status === 'ASSIGNED') {
        actions.appendChild(makeButton('Start work', 'btn-primary', () => changeStatus(r.id, 'IN_PROGRESS')));
    }
    if (r.status === 'IN_PROGRESS') {
        actions.appendChild(makeButton('Mark completed', 'btn-success', () => changeStatus(r.id, 'COMPLETED')));
    }
    if (r.status === 'ASSIGNED' || r.status === 'IN_PROGRESS') {
        actions.appendChild(makeButton('Requester details', 'btn-outline-secondary', () => showDetails(r.id, details)));
    }

    li.appendChild(actions);
    li.appendChild(details);
    return li;
}

function makeButton(label, style, onClick) {
    const b = document.createElement('button');
    b.type = 'button';
    b.className = 'btn btn-sm ' + style;
    b.textContent = label;
    b.addEventListener('click', onClick);
    return b;
}

async function changeStatus(id, status) {
    try {
        await API.request('/api/caregiver/requests/' + id + '/status', {
            method: 'PATCH',
            body: { status: status }
        });
        showMessage('Status updated.', 'success');
        refreshAll();
    } catch (error) {
        showMessage(error.message, 'danger');
    }
}

async function showDetails(id, box) {
    try {
        const d = await API.request('/api/caregiver/requests/' + id + '/requester');
        box.innerHTML = '';
        addLine(box, 'Name: ' + d.name);
        addLine(box, 'Phone: ' + d.phone);

        const p = d.accessibilityProfile;
        if (p) {
            addLine(box, 'Disability: ' + (p.disabilityType || 'not stated'));
            addLine(box, 'Notes: ' + (p.additionalNotes || 'none'));
        } else {
            addLine(box, 'No accessibility profile saved.');
        }

        if (d.emergencyContacts && d.emergencyContacts.length > 0) {
            addLine(box, 'Emergency contacts:');
            d.emergencyContacts.forEach((c) => addLine(box, ' - ' + c.name + ' ' + c.phone));
        }
    } catch (error) {
        showMessage(error.message, 'danger');
    }
}

function addLine(box, text) {
    const div = document.createElement('div');
    div.textContent = text;     // textContent keeps user-typed text from running as HTML
    box.appendChild(div);
}

refreshAll();

refreshAll();