const NS = 'http://ledger.com/ws/users';


function xmlEscape(s) {
    return String(s).replace(/&/g, '&amp;').replace(/</g, '&lt;')
        .replace(/>/g, '&gt;').replace(/"/g, '&quot;');
}

// operation = 'login' | 'signup' | 'getProfile' | 'getAllUsers'
async function soapCall(operation, fields = {}, secured = false) {
    const inner = Object.entries(fields)
        .map(([k, v]) => `<u:${k}>${xmlEscape(v)}</u:${k}>`).join('');
    const xml =
        `<soapenv:Envelope xmlns:soapenv="http://schemas.xmlsoap.org/soap/envelope/" xmlns:u="${NS}">` +
        `<soapenv:Header/><soapenv:Body><u:${operation}Request>${inner}</u:${operation}Request>` +
        `</soapenv:Body></soapenv:Envelope>`;

    const headers = { 'Content-Type': 'text/xml;charset=UTF-8' };
    if (secured) headers['Authorization'] = 'Bearer ' + sessionStorage.getItem('token');

    const res = await fetch('/ws', { method: 'POST', headers, body: xml });
    const text = await res.text();
    const doc = new DOMParser().parseFromString(text, 'text/xml');

    const fault = doc.getElementsByTagNameNS('*', 'Fault')[0];
    if (fault) {
        const fs = fault.getElementsByTagName('faultstring')[0];
        throw new Error(fs ? fs.textContent : 'SOAP Fault');
    }
    const resp = doc.getElementsByTagNameNS(NS, operation + 'Response')[0];
    if (!resp) throw new Error('Unexpected response from server');
    return resp;
}

// read a direct child's text, e.g. field(resp, 'message')
function field(el, name) {
    const n = el.getElementsByTagNameNS(NS, name)[0];
    return n ? n.textContent : '';
}

function logout() {
    sessionStorage.clear();
    window.location.href = '/login.html';
}