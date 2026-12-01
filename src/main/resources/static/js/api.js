async function api(url, method = 'GET', body = null, secured = false) {
    const headers = { 'Content-Type': 'application/json' };
    if (secured) headers['Authorization'] = 'Bearer ' + sessionStorage.getItem('token');

    const res = await fetch(url, {
        method,
        headers,
        body: body ? JSON.stringify(body) : null
    });

    if (secured && (res.status === 401 || res.status === 403)) {
        // 401 = bad/expired token, 403 = forbidden (callers may handle it)
        if (res.status === 401) logout();
        return { success: false, message: 'Not authorized', status: res.status };
    }

    try {
        return await res.json();
    } catch (e) {
        return { success: false, message: 'Server error (' + res.status + ')' };
    }
}

function logout() {
    sessionStorage.clear();
    window.location.href = '/login';
}