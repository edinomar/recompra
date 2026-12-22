(function () {
  var csrf;
  var message = document.getElementById("adminMessage");
  function api(method, url, body) {
    var headers = {};
    if (body) headers["Content-Type"] = "application/json";
    if (method !== "GET") headers[csrf.headerName] = csrf.token;
    return fetch(url, { method: method, headers: headers, credentials: "same-origin", body: body ? JSON.stringify(body) : undefined })
      .then(function (response) {
        if (response.status === 401) { window.location.replace("/login.html"); throw new Error("Sessão encerrada"); }
        return response.text().then(function (text) {
          var data = text ? JSON.parse(text) : null;
          if (!response.ok) throw new Error(data && data.detail ? data.detail : "Não foi possível concluir a operação.");
          return data;
        });
      });
  }
  function notify(text, error) {
    message.textContent = text;
    message.className = "admin-alert" + (error ? " error" : "");
    message.hidden = false;
  }
  function load() {
    return Promise.all([api("GET", "/api/admin/pharmacies"), api("GET", "/api/admin/users")]).then(function (result) {
      var select = document.getElementById("userPharmacy");
      var previous = select.value;
      select.innerHTML = '<option value="">Selecione uma farmácia</option>' + result[0].map(function (p) {
        return '<option value="' + p.id + '">' + escapeHtml(p.name) + '</option>';
      }).join("");
      if (result[0].some(function (p) { return p.id === previous; })) select.value = previous;
      document.getElementById("pharmacyList").innerHTML = result[0].length ? result[0].map(function (p) {
        return '<div class="admin-list-row"><b>' + escapeHtml(p.name) + '</b></div>';
      }).join("") : '<p class="muted">Nenhuma farmácia cadastrada.</p>';
      document.getElementById("userList").innerHTML = result[1].length ? result[1].map(function (u) {
        var role = u.role === "SYSTEM_ADMIN" ? "Administrador do sistema" : (u.role === "PHARMACY_ADMIN" ? "Administrador da farmácia" : "Usuário da farmácia");
        return '<div class="admin-list-row"><b>' + escapeHtml(u.name) + '</b><span>' + escapeHtml(u.email) + '</span><small>' + escapeHtml(u.pharmacyName || "Sistema") + ' · ' + role + '</small></div>';
      }).join("") : '<p class="muted">Nenhum usuário cadastrado.</p>';
    });
  }
  function escapeHtml(value) {
    return String(value).replace(/[&<>"']/g, function (c) { return { "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c]; });
  }
  document.getElementById("pharmacyForm").addEventListener("submit", function (event) {
    event.preventDefault();
    var name = document.getElementById("pharmacyName").value.trim();
    api("POST", "/api/admin/pharmacies", { name: name }).then(function () {
      event.target.reset(); notify("Farmácia cadastrada."); return load();
    }).catch(function (error) { notify(error.message, true); });
  });
  document.getElementById("userForm").addEventListener("submit", function (event) {
    event.preventDefault();
    var form = event.target;
    var data = { name: form.name.value.trim(), email: form.email.value.trim(), password: form.password.value,
      pharmacyId: form.pharmacyId.value, role: form.role.value };
    api("POST", "/api/admin/users", data).then(function () {
      form.reset(); notify("Usuário criado. Passe a senha inicial à pessoa por um canal seguro."); return load();
    }).catch(function (error) { notify(error.message, true); });
  });
  document.getElementById("logoutButton").addEventListener("click", function () {
    var form = document.createElement("form");
    form.method = "post";
    form.action = "/logout";
    var token = document.createElement("input");
    token.type = "hidden";
    token.name = "_csrf";
    token.value = csrf.token;
    form.appendChild(token);
    document.body.appendChild(form);
    form.submit();
  });
  fetch("/api/auth/csrf", { credentials: "same-origin" }).then(function (response) { return response.json(); }).then(function (value) {
    csrf = value;
    return load();
  }).catch(function (error) { notify(error.message || "Não foi possível carregar os dados.", true); });
})();
