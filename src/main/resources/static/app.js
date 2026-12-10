// Shared by the sign-in and register pages. The forms also work without JavaScript (plain POST).
fetch('/version').then(r => r.json()).then(v => {
    document.querySelectorAll('[data-version]').forEach(el => { el.textContent = 'v' + v.version; });
});

function showAlert(box, kind, text) {
    box.className = 'alert ' + kind;
    box.textContent = text;
    box.hidden = false;
}

// The server answers with a small HTML page; its .msg element holds the message.
async function messageOf(res) {
    const doc = new DOMParser().parseFromString(await res.text(), 'text/html');
    return doc.querySelector('.msg')?.textContent || ('Something went wrong (HTTP ' + res.status + ').');
}

async function submit(form, onDone) {
    const button = form.querySelector('button');
    button.disabled = true;
    try {
        const res = await fetch(form.action, { method: 'POST', body: new URLSearchParams(new FormData(form)), redirect: 'manual' });
        await onDone(res);
    } catch {
        showAlert(document.getElementById('alert'), 'err', 'Could not reach the server.');
    } finally {
        button.disabled = false;
    }
}
