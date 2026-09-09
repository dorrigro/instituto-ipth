document.addEventListener("submit", function (e) {
    var t = e.target;
    if (!(t instanceof HTMLFormElement)) return;
    var btn = e.submitter instanceof HTMLElement ? e.submitter : t.querySelector("[data-confirm]");
    if (!btn || !btn.hasAttribute("data-confirm")) return;
    var msg = btn.getAttribute("data-confirm");
    if (msg && !window.confirm(msg)) {
        e.preventDefault();
    }
});

document.querySelectorAll("[data-print]").forEach(function (b) {
    b.addEventListener("click", function () { window.print(); });
});

(function () {
    var root = document.querySelector("[data-live-caixa]");
    if (!root) return;
    var conta = root.getAttribute("data-conta-id");
    function aplicar(d) {
        root.querySelectorAll("[data-live]").forEach(function (el) {
            var k = el.getAttribute("data-live");
            if (k && d[k] != null) el.textContent = d[k];
        });
        (d.contas || []).forEach(function (c) {
            document.querySelectorAll("[data-conta-card='" + c.id + "']").forEach(function (card) {
                card.querySelectorAll("[data-live-conta]").forEach(function (el) {
                    var k = el.getAttribute("data-live-conta");
                    if (k && c[k] != null) el.textContent = c[k];
                });
            });
        });
    }
    function puxar() {
        var url = "/financeiro/totais" + (conta ? "?contaId=" + encodeURIComponent(conta) : "");
        fetch(url, { headers: { Accept: "application/json" }, credentials: "same-origin" })
            .then(function (r) { return r.ok ? r.json() : null; })
            .then(function (d) { if (d) aplicar(d); })
            .catch(function () {});
    }
    setInterval(puxar, 5000);
    document.addEventListener("visibilitychange", function () {
        if (!document.hidden) puxar();
    });
})();

(function () {
    var botoes = document.querySelectorAll("[data-of-connect]");
    if (!botoes.length) return;
    function csrf() {
        var i = document.querySelector('input[name="_csrf"]');
        return i ? { name: i.getAttribute("name") || "_csrf", value: i.value } : { name: "_csrf", value: "" };
    }
    function vincular(contaId, itemId) {
        var f = document.createElement("form");
        f.method = "post";
        f.action = "/financeiro/contas/" + contaId + "/open-finance";
        var tok = csrf();
        [["hidden", tok.name, tok.value], ["hidden", "itemId", itemId || ""]].forEach(function (row) {
            var el = document.createElement("input");
            el.type = row[0];
            el.name = row[1];
            el.value = row[2];
            f.appendChild(el);
        });
        document.body.appendChild(f);
        f.submit();
    }
    botoes.forEach(function (btn) {
        btn.addEventListener("click", function () {
            var id = btn.getAttribute("data-of-connect");
            fetch("/financeiro/open-finance/token", { credentials: "same-origin", headers: { Accept: "application/json" } })
                .then(function (r) { return r.ok ? r.json() : Promise.reject(); })
                .then(function (d) {
                    if (d.fluxo === "pluggy") {
                        function abrir() {
                            var w = new window.PluggyConnect({
                                connectToken: d.accessToken,
                                includeSandbox: false,
                                onSuccess: function (item) {
                                    var itemId = item && ((item.item && item.item.id) || item.id);
                                    vincular(id, itemId);
                                }
                            });
                            w.init();
                        }
                        if (window.PluggyConnect) {
                            abrir();
                            return;
                        }
                        var s = document.createElement("script");
                        s.src = "https://cdn.pluggy.ai/pluggy-connect/latest/pluggy-connect.js";
                        s.onload = abrir;
                        document.head.appendChild(s);
                        return;
                    }
                    if (d.fluxo === "banco") {
                        window.location.href = "/financeiro/open-finance/ir?contaId=" + encodeURIComponent(id);
                        return;
                    }
                    window.alert("Open Finance ainda não está configurado para autorização bancária.");
                })
                .catch(function () {
                    window.alert("Não foi possível iniciar a autorização do banco.");
                });
        });
    });
})();

(function () {
    function soDigitos(v) {
        return (v || "").replace(/\D/g, "").slice(0, 11);
    }
    function formatarCpf(d) {
        var n = soDigitos(d);
        if (n.length > 9) return n.slice(0, 3) + "." + n.slice(3, 6) + "." + n.slice(6, 9) + "-" + n.slice(9);
        if (n.length > 6) return n.slice(0, 3) + "." + n.slice(3, 6) + "." + n.slice(6);
        if (n.length > 3) return n.slice(0, 3) + "." + n.slice(3);
        return n;
    }
    document.querySelectorAll("[data-cpf-mask]").forEach(function (el) {
        if (!(el instanceof HTMLInputElement)) return;
        function aplicar() {
            if ((el.value || "").indexOf("*") >= 0) return;
            var fmt = formatarCpf(el.value);
            if (el.value !== fmt) el.value = fmt;
        }
        el.addEventListener("keydown", function (e) {
            if (e.ctrlKey || e.metaKey || e.altKey) return;
            var mascarado = (el.value || "").indexOf("*") >= 0;
            if (mascarado && (e.key === "Backspace" || e.key === "Delete")) {
                e.preventDefault();
                el.value = "";
                return;
            }
            if (e.key.length === 1 && !/[0-9]/.test(e.key)) {
                e.preventDefault();
                return;
            }
            if (mascarado && e.key.length === 1 && /[0-9]/.test(e.key)) {
                e.preventDefault();
                el.value = formatarCpf(e.key);
            }
        });
        el.addEventListener("input", aplicar);
        el.addEventListener("paste", function () {
            setTimeout(aplicar, 0);
        });
        aplicar();
    });
})();

(function () {
    var form = document.querySelector("form[data-paciente-novo='true']");
    if (!(form instanceof HTMLFormElement)) return;
    var aviso = "Preencha todos os campos antes de sair desta tela.";
    function cpfOk() {
        var cpf = form.querySelector("[name='cpf']");
        return cpf instanceof HTMLInputElement && soDigitosForm(cpf.value).length === 11;
    }
    function soDigitosForm(v) {
        return (v || "").replace(/\D/g, "");
    }
    function completo() {
        return form.checkValidity() && cpfOk();
    }
    function travar(e) {
        if (completo()) return false;
        if (e) e.preventDefault();
        window.alert(aviso);
        form.reportValidity();
        return true;
    }
    form.addEventListener("submit", function (e) {
        if (!completo()) {
            e.preventDefault();
            window.alert(aviso);
            form.reportValidity();
            return;
        }
        form.dataset.liberado = "1";
    });
    window.addEventListener("beforeunload", function (e) {
        if (form.dataset.liberado === "1" || completo()) return;
        e.preventDefault();
        e.returnValue = aviso;
    });
    document.addEventListener("click", function (e) {
        var a = e.target instanceof Element ? e.target.closest("a[href]") : null;
        if (!a) return;
        var href = a.getAttribute("href") || "";
        if (!href || href.charAt(0) === "#") return;
        travar(e);
    }, true);
    document.addEventListener("submit", function (e) {
        if (e.target === form) return;
        if (!(e.target instanceof HTMLFormElement)) return;
        var action = e.target.getAttribute("action") || "";
        if (action.indexOf("/sair") >= 0) return;
        travar(e);
    }, true);
})();

(function () {
    var form = document.querySelector("[data-ficha-editor]");
    if (!(form instanceof HTMLFormElement)) return;
    var area = form.querySelector(".editor-area");
    var hidden = form.querySelector("input[name='html']");
    var file = form.querySelector("[data-editor-file]");
    if (!(area instanceof HTMLElement) || !(hidden instanceof HTMLInputElement)) return;
    function cmd(name, val) {
        area.focus();
        document.execCommand(name, false, val || null);
    }
    form.querySelectorAll("[data-cmd]").forEach(function (b) {
        b.addEventListener("click", function (e) {
            e.preventDefault();
            var c = b.getAttribute("data-cmd");
            var val = b.getAttribute("data-val");
            if (c === "formatBlock") val = val ? "<" + val + ">" : "<p>";
            cmd(c, val);
        });
    });
    var tam = form.querySelector("[data-font-size]");
    if (tam) tam.addEventListener("change", function () {
        if (tam.value) cmd("fontSize", tam.value);
        tam.selectedIndex = 0;
    });
    var fore = form.querySelector("[data-fore]");
    if (fore) fore.addEventListener("input", function () { cmd("foreColor", fore.value); });
    var back = form.querySelector("[data-back]");
    if (back) back.addEventListener("input", function () { cmd("hiliteColor", back.value); });
    var linkBtn = form.querySelector("[data-editor-link]");
    if (linkBtn) linkBtn.addEventListener("click", function (e) {
        e.preventDefault();
        var u = window.prompt("Endereço do link (https://…)", "https://");
        if (u) cmd("createLink", u);
    });
    var imgBtn = form.querySelector("[data-editor-img]");
    if (imgBtn && file instanceof HTMLInputElement) {
        imgBtn.addEventListener("click", function (e) {
            e.preventDefault();
            file.click();
        });
        file.addEventListener("change", function () {
            if (!file.files || !file.files[0]) return;
            var fd = new FormData();
            var tok = form.querySelector('input[name="_csrf"]');
            if (tok instanceof HTMLInputElement) fd.append("_csrf", tok.value);
            fd.append("arquivo", file.files[0]);
            var url = file.getAttribute("data-upload");
            fetch(url, {
                method: "POST",
                body: fd,
                credentials: "same-origin",
                headers: tok instanceof HTMLInputElement ? { "X-XSRF-TOKEN": tok.value } : {}
            }).then(function (r) { return r.json().then(function (j) { return { ok: r.ok, j: j }; }); })
                .then(function (x) {
                    if (!x.ok || !x.j.url) {
                        window.alert(x.j && x.j.erro ? x.j.erro : "Não foi possível inserir a imagem.");
                        return;
                    }
                    cmd("insertImage", x.j.url);
                })
                .catch(function () { window.alert("Não foi possível inserir a imagem."); })
                .finally(function () { file.value = ""; });
        });
    }
    document.addEventListener("selectionchange", function () {
        if (!area.contains(document.getSelection() && document.getSelection().anchorNode)) return;
        form.querySelectorAll("[data-cmd]").forEach(function (b) {
            var c = b.getAttribute("data-cmd");
            if (!c || c === "formatBlock" || c === "undo" || c === "redo" || c === "removeFormat" || c === "indent" || c === "outdent") return;
            try { b.classList.toggle("on", document.queryCommandState(c)); } catch (err) {}
        });
    });
    form.addEventListener("submit", function () {
        hidden.value = area.innerHTML;
    });
})();

(function () {
    var drop = document.querySelector("[data-anexo-drop]");
    if (!(drop instanceof HTMLFormElement)) return;
    var input = drop.querySelector("input[type=file]");
    if (!(input instanceof HTMLInputElement)) return;
    ["dragenter", "dragover"].forEach(function (ev) {
        drop.addEventListener(ev, function (e) { e.preventDefault(); drop.classList.add("on"); });
    });
    ["dragleave", "drop"].forEach(function (ev) {
        drop.addEventListener(ev, function (e) { e.preventDefault(); drop.classList.remove("on"); });
    });
    drop.addEventListener("drop", function (e) {
        var files = e.dataTransfer && e.dataTransfer.files;
        if (!files || !files[0]) return;
        var dt = new DataTransfer();
        dt.items.add(files[0]);
        input.files = dt.files;
        nomeArquivo();
        drop.submit();
    });
    input.addEventListener("change", nomeArquivo);
    drop.addEventListener("submit", function (e) {
        if (!input.files || !input.files[0]) {
            e.preventDefault();
            input.click();
        }
    });
    function nomeArquivo() {
        var el = drop.querySelector("[data-anexo-nome]");
        if (el && input.files && input.files[0]) el.textContent = input.files[0].name;
    }
})();

document.addEventListener("click", function (e) {
    document.querySelectorAll("details.bell").forEach(function (d) {
        if (!d.contains(e.target)) d.removeAttribute("open");
    });
});

(function () {
    var msg = "A confirmação deve ser idêntica à nova senha.";
    document.querySelectorAll("[data-senha-confirma]").forEach(function (conf) {
        var form = conf.form;
        if (!form) return;
        var nova = form.querySelector("[data-senha-nova]");
        if (!nova) return;
        var wrap = conf.closest(".confirma-senha");
        function checar() {
            var ok = !conf.value || conf.value === nova.value;
            conf.setCustomValidity(ok ? "" : msg);
            if (wrap) wrap.classList.toggle("diferente", !ok && (conf.value.length > 0 || document.activeElement === conf));
        }
        ["input", "change", "blur"].forEach(function (ev) {
            conf.addEventListener(ev, checar);
            nova.addEventListener(ev, checar);
        });
        conf.addEventListener("focus", checar);
        form.addEventListener("submit", checar);
    });
})();

(function () {
    var form = document.querySelector("[data-novo-lancamento]");
    if (!(form instanceof HTMLFormElement)) return;
    var tipo = form.querySelector("[name='tipo']");
    var pac = form.querySelector("[name='pacienteId']");
    var vazio = pac instanceof HTMLSelectElement ? pac.querySelector("option[value='']") : null;
    function syncPaciente() {
        if (!(tipo instanceof HTMLSelectElement) || !(pac instanceof HTMLSelectElement) || !vazio) return;
        var entrada = tipo.value === "ENTRADA";
        vazio.textContent = entrada
            ? (vazio.getAttribute("data-pac-entrada") || "Selecione o paciente")
            : (vazio.getAttribute("data-pac-retirada") || "Sem paciente");
        pac.required = entrada;
        if (!entrada) {
            pac.setCustomValidity("");
        }
    }
    if (tipo) tipo.addEventListener("change", syncPaciente);
    syncPaciente();
})();

(function () {
    document.querySelectorAll("[data-valor-mask]").forEach(function (el) {
        if (!(el instanceof HTMLInputElement)) return;
        function soDigitos(v) {
            return (v || "").replace(/\D/g, "").slice(0, 7);
        }
        function formatar(d) {
            var n = soDigitos(d);
            if (!n) return "";
            while (n.length < 3) n = "0" + n;
            var reais = n.slice(0, -2).replace(/^0+(?=\d)/, "") || "0";
            return reais + "," + n.slice(-2);
        }
        function aplicar() {
            var fmt = formatar(el.value);
            if (el.value !== fmt) el.value = fmt;
        }
        el.addEventListener("input", aplicar);
        el.addEventListener("blur", aplicar);
        aplicar();
    });
})();

(function () {
    var pac = document.querySelector("select[name='pacienteId'][data-pref-terapeuta]");
    var ter = document.querySelector("select[name='terapeutaId']");
    if (!(pac instanceof HTMLSelectElement) || !(ter instanceof HTMLSelectElement)) return;
    pac.addEventListener("change", function () {
        var opt = pac.selectedOptions[0];
        var id = opt ? opt.getAttribute("data-terapeuta") : "";
        if (id) ter.value = id;
    });
})();

(function () {
    document.querySelectorAll("[data-copy]").forEach(function (el) {
        el.addEventListener("click", function () {
            var v = el.getAttribute("data-copy") || "";
            if (v.charAt(0) === "/") v = window.location.origin + v;
            if (navigator.clipboard && navigator.clipboard.writeText) {
                navigator.clipboard.writeText(v).catch(function () {});
            }
        });
    });
})();
