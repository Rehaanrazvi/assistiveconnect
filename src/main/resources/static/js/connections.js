// Caregiver connections in the browser.
// dashboard.html: invite a caregiver, see my caregivers, answer invitations.
// caregiver.html: answer invitations, see the people I look after.
// Everything sits inside one function so its names cannot clash with the page's own script.
(function () {

    const BADGE = { PENDING: 'warning', ACCEPTED: 'success', DECLINED: 'secondary', REMOVED: 'secondary' };
    const LABEL = { PENDING: 'Waiting', ACCEPTED: 'Active', DECLINED: 'Declined', REMOVED: 'Removed' };

    function $(id) {
        return document.getElementById(id);
    }

    // Use the page's own message box (both pages define showMessage)
    function say(text, type) {
        if (typeof showMessage === 'function') {
            showMessage(text, type);
        }
    }

    function formatDate(iso) {
        return iso ? new Date(iso).toLocaleDateString('en-IN') : '';
    }

    function emptyRow(text) {
        const li = document.createElement('li');
        li.className = 'list-group-item text-muted';
        li.textContent = text;
        return li;
    }

    function makeButton(label, style, ariaLabel, onClick) {
        const b = document.createElement('button');
        b.type = 'button';
        b.className = 'btn btn-sm ' + style;
        b.textContent = label;
        b.setAttribute('aria-label', ariaLabel);   // so a screen reader says WHO, not just "Accept"
        b.addEventListener('click', onClick);
        return b;
    }

    // Send one POST, then refresh whatever changed
    async function act(buttons, path, doneText) {
        buttons.forEach((b) => { b.disabled = true; });
        try {
            await API.request(path, { method: 'POST' });
            say(doneText, 'success');
            refreshConnections();
            // On the caregiver page the request lists can change too
            if (typeof refreshAll === 'function') {
                refreshAll();
            }
        } catch (error) {
            say(error.message, 'danger');
            buttons.forEach((b) => { b.disabled = false; });
        }
    }

    // ---------------- Invitations for me (both pages) ----------------

    async function loadInvitations() {
        const list = $('invitation-list');
        if (!list) return;
        try {
            const items = await API.request('/api/connections/invitations');
            list.innerHTML = '';
            if (items.length === 0) {
                list.appendChild(emptyRow('No invitations right now.'));
                return;
            }
            items.forEach((inv) => list.appendChild(buildInvitation(inv)));
        } catch (error) {
            say(error.message, 'danger');
        }
    }

    function buildInvitation(inv) {
        const li = document.createElement('li');
        li.className = 'list-group-item';

        const title = document.createElement('strong');
        title.textContent = inv.inviterName + ' would like you as their caregiver';

        const note = document.createElement('div');
        note.className = 'small text-muted mt-1';
        note.textContent = 'Expires ' + formatDate(inv.expiresAt)
            + '. If you do not know this person, decline.';

        const actions = document.createElement('div');
        actions.className = 'd-flex flex-wrap gap-2 mt-2';
        const accept = makeButton('Accept', 'btn-primary', 'Accept invitation from ' + inv.inviterName,
            () => act([accept, decline], '/api/connections/' + inv.id + '/accept', 'Invitation accepted.'));
        const decline = makeButton('Decline', 'btn-outline-secondary', 'Decline invitation from ' + inv.inviterName,
            () => act([accept, decline], '/api/connections/' + inv.id + '/decline', 'Invitation declined.'));
        actions.appendChild(accept);
        actions.appendChild(decline);

        li.appendChild(title);
        li.appendChild(note);
        li.appendChild(actions);
        return li;
    }

    // ---------------- My caregivers (user page) ----------------

    async function loadMyCaregivers() {
        const list = $('caregiver-list');
        if (!list) return;
        try {
            const items = await API.request('/api/connections');
            list.innerHTML = '';
            if (items.length === 0) {
                list.appendChild(emptyRow('No caregivers yet. Invite one of your contacts below.'));
                return;
            }
            items.forEach((c) => list.appendChild(buildCaregiverItem(c)));
        } catch (error) {
            say(error.message, 'danger');
        }
    }

    function buildCaregiverItem(c) {
        const li = document.createElement('li');
        li.className = 'list-group-item';

        const top = document.createElement('div');
        top.className = 'd-flex justify-content-between align-items-center gap-2';
        const who = document.createElement('strong');
        who.textContent = c.inviteeEmail;
        const badge = document.createElement('span');
        const expired = c.expired;
        badge.className = 'badge text-bg-' + (expired ? 'secondary' : (BADGE[c.status] || 'secondary'));
        badge.textContent = expired ? 'Expired' : (LABEL[c.status] || c.status);
        top.appendChild(who);
        top.appendChild(badge);

        const when = document.createElement('div');
        when.className = 'small text-muted';
        when.textContent = 'Invited ' + formatDate(c.invitedAt);

        li.appendChild(top);
        li.appendChild(when);

        if (c.status === 'ACCEPTED') {
            const remove = makeButton('Remove', 'btn-outline-danger mt-2', 'Remove caregiver ' + c.inviteeEmail, () => {
                if (!confirm('Remove this caregiver? Any requests they were handling go back to waiting.')) {
                    return;
                }
                act([remove], '/api/connections/' + c.id + '/remove', 'Caregiver removed.');
            });
            li.appendChild(remove);
        }
        return li;
    }

    // ---------------- Invite form (user page) ----------------

    async function loadInvitableContacts() {
        const select = $('invite-contact');
        if (!select) return;
        try {
            const contacts = await API.request('/api/contacts');
            const keep = select.value;
            const withEmail = contacts.filter((c) => c.email);

            select.innerHTML = '';
            const first = document.createElement('option');
            first.value = '';
            first.textContent = withEmail.length === 0
                ? 'Add an email to a contact first' : 'Choose a contact...';
            select.appendChild(first);
            withEmail.forEach((c) => {
                const option = document.createElement('option');
                option.value = c.id;
                option.textContent = c.name + ' (' + c.email + ')';
                select.appendChild(option);
            });
            if (Array.from(select.options).some((o) => o.value === keep)) {
                select.value = keep;
            }
            $('invite-btn').disabled = withEmail.length === 0;
        } catch (error) {
            say(error.message, 'danger');
        }
    }

    function setUpInviteForm() {
        const form = $('invite-form');
        if (!form) return;
        const select = $('invite-contact');
        const button = $('invite-btn');

        // Pick up contacts added since the page loaded
        select.addEventListener('focus', loadInvitableContacts);

        form.addEventListener('submit', async (event) => {
            event.preventDefault();
            if (!select.value) {
                say('Choose a contact first.', 'warning');
                return;
            }
            button.disabled = true;
            try {
                const result = await API.request('/api/connections/invite', {
                    method: 'POST',
                    body: { contactId: Number(select.value) }
                });
                say('Invitation sent to ' + result.inviteeEmail + '. They have 7 days to accept.', 'success');
                loadMyCaregivers();
            } catch (error) {
                say(error.message, 'danger');
            } finally {
                button.disabled = false;
            }
        });
    }

    // ---------------- People I look after (caregiver page) ----------------

    async function loadCaringFor() {
        const list = $('caring-list');
        if (!list) return;
        try {
            const items = await API.request('/api/connections/caring-for');
            list.innerHTML = '';
            if (items.length === 0) {
                list.appendChild(emptyRow('Nobody yet. Accept an invitation to start helping someone.'));
                return;
            }
            items.forEach((c) => list.appendChild(buildCaringItem(c)));
        } catch (error) {
            say(error.message, 'danger');
        }
    }

    function buildCaringItem(c) {
        const li = document.createElement('li');
        li.className = 'list-group-item d-flex justify-content-between align-items-center gap-2';

        const info = document.createElement('div');
        const name = document.createElement('strong');
        name.textContent = c.userName;
        const since = document.createElement('div');
        since.className = 'small text-muted';
        since.textContent = 'Since ' + formatDate(c.connectedSince);
        info.appendChild(name);
        info.appendChild(since);

        const leave = makeButton('Leave', 'btn-outline-danger', 'Stop helping ' + c.userName, () => {
            if (!confirm('Stop helping ' + c.userName + '? Requests you were handling for them go back to waiting.')) {
                return;
            }
            act([leave], '/api/connections/' + c.id + '/remove', 'You are no longer connected.');
        });

        li.appendChild(info);
        li.appendChild(leave);
        return li;
    }

    // ---------------- Start ----------------

    function refreshConnections() {
        loadInvitations();
        loadMyCaregivers();
        loadCaringFor();
        loadInvitableContacts();
    }

    setUpInviteForm();
    refreshConnections();
})();