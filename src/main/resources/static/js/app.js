document.addEventListener("submit", function (e) {
    var t = e.target;
    if (!(t instanceof HTMLFormElement)) return;
    var btn = t.querySelector("[data-confirm]");
    if (!btn) return;
    var msg = btn.getAttribute("data-confirm");
    if (msg && !window.confirm(msg)) {
        e.preventDefault();
    }
});
