(function () {
    const baseUrl = window.location.origin;
    window.UMS_BASE_URL = baseUrl;

    const nativeFetch = window.fetch.bind(window);
    window.fetch = function (input, init) {
        const urlStr = typeof input === "string" ? input : (input && input.url ? input.url : "");
        const isBackendCall =
            urlStr.startsWith("/") ||
            urlStr.startsWith(baseUrl) ||
            urlStr.startsWith("http://localhost:8080");

        if (!isBackendCall) {
            return nativeFetch(input, init);
        }

        const options = Object.assign({}, init || {});
        if (!options.credentials) {
            options.credentials = "include";
        }

        const headers = new Headers(options.headers || (input instanceof Request ? input.headers : undefined));
        try {
            const raw = localStorage.getItem("ums_user");
            if (raw) {
                const user = JSON.parse(raw);
                if (user && user.token && !headers.has("Authorization")) {
                    headers.set("Authorization", "Bearer " + user.token);
                }
            }
        } catch (_) {
        }
        options.headers = headers;

        return nativeFetch(input, options).then(function (response) {
            if (response.status === 401) {
                try { localStorage.removeItem("ums_user"); } catch (_) {}
                if (window.location.pathname.endsWith("login.html") || window.location.pathname === "/") {
                    return response;
                }
                sessionStorage.setItem("ums_auth_required", "Your session expired. Please sign in again.");
                window.location.href = "/login.html";
            }
            return response;
        });
    };
})();
