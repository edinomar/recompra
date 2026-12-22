(function () {
  var csrf;
  var message = document.getElementById("adminMessage");
  var usersById = {};
  var editingUserId = null;
  var resettingUserId = null;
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
      usersById = {};
      result[1].forEach(function (user) { usersById[user.id] = user; });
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
        var role = u.role === "SYSTEM_ADMIN" ? "Administrador do sistema" : (u.role === "PHARMACY_ADMIN" ? "Administrador da farmacia" : "Usuario da farmacia");
        var actions = '<div class="admin-row-actions">' +
          (u.role === "SYSTEM_ADMIN" ? "" : '<button type="button" data-action="edit" data-user-id="' + u.id + '">Editar</button>') +
          '<button type="button" data-action="reset" data-user-id="' + u.id + '">Redefinir senha</button></div>';
        return '<div class="admin-list-row"><b>' + escapeHtml(u.name) + '</b><span>' + escapeHtml(u.email) + '</span><small>' + escapeHtml(u.pharmacyName || "Sistema") + ' &middot; ' + role + ' &middot; ' + (u.enabled ? "Ativo" : "Desativado") + '</small>' + actions + '</div>';
      }).join("") : '<p class="muted">Nenhum usuario cadastrado.</p>';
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
  function cancelUserEdit() {
    editingUserId = null;
    var form = document.getElementById("userForm");
    form.reset();
    document.getElementById("createPasswordFields").hidden = false;
    document.getElementById("userPassword").required = true;
    document.getElementById("userEnabledFields").hidden = true;
    document.getElementById("userSubmit").textContent = "Criar usuario";
    document.getElementById("cancelUserEdit").hidden = true;
    document.getElementById("userFormTitle").textContent = "Cadastrar usuario";
    document.getElementById("userFormEyebrow").textContent = "NOVO ACESSO";
    var panel = document.getElementById("userFormPanel");
    panel.classList.remove("is-active", "is-editing");
    document.body.classList.remove("form-open");
  }
  function beginUserEdit(user) {
    editingUserId = user.id;
    var form = document.getElementById("userForm");
    form.elements.namedItem("name").value = user.name;
    form.elements.namedItem("email").value = user.email;
    form.elements.namedItem("pharmacyId").value = user.pharmacyId;
    form.elements.namedItem("role").value = user.role;
    document.getElementById("userEnabled").value = String(user.enabled);
    document.getElementById("createPasswordFields").hidden = true;
    document.getElementById("userPassword").required = false;
    document.getElementById("userEnabledFields").hidden = false;
    document.getElementById("userSubmit").textContent = "Salvar alteracoes";
    document.getElementById("cancelUserEdit").hidden = false;
    document.getElementById("userFormTitle").textContent = "Editar usuario";
    document.getElementById("userFormEyebrow").textContent = "EDICAO DO ACESSO";
    var panel = document.getElementById("userFormPanel");
    panel.classList.add("is-active", "is-editing");
    document.body.classList.add("form-open");
    form.scrollIntoView({ behavior: "smooth", block: "center" });
    form.elements.namedItem("name").focus();
  }
  function closeResetPanel() {
    var panel = document.getElementById("resetPasswordPanel");
    panel.hidden = true;
    panel.classList.remove("is-active");
    document.body.classList.remove("form-open");
    document.getElementById("resetPasswordForm").reset();
    resettingUserId = null;
  }
  document.getElementById("userForm").addEventListener("submit", function (event) {
    event.preventDefault();
    var form = event.target;
    var data = {
      name: form.elements.namedItem("name").value.trim(),
      email: form.elements.namedItem("email").value.trim(),
      pharmacyId: form.elements.namedItem("pharmacyId").value,
      role: form.elements.namedItem("role").value
    };
    var request;
    if (editingUserId) {
      data.enabled = document.getElementById("userEnabled").value === "true";
      request = api("PUT", "/api/admin/users/" + editingUserId, data);
    } else {
      data.password = document.getElementById("userPassword").value;
      request = api("POST", "/api/admin/users", data);
    }
    request.then(function () {
      var wasEditing = !!editingUserId;
      cancelUserEdit();
      notify(wasEditing ? "Usuario atualizado." : "Usuario criado. Passe a senha inicial por um canal seguro.");
      return load();
    }).catch(function (error) { notify(error.message, true); });
  });
  document.getElementById("cancelUserEdit").addEventListener("click", cancelUserEdit);
  document.getElementById("userList").addEventListener("click", function (event) {
    var button = event.target.closest("button[data-action]");
    if (!button) return;
    var user = usersById[button.getAttribute("data-user-id")];
    if (!user) return;
    if (button.getAttribute("data-action") === "edit") {
      beginUserEdit(user);
      return;
    }
    resettingUserId = user.id;
    document.getElementById("resetUserName").textContent = user.name;
    var panel = document.getElementById("resetPasswordPanel");
    panel.hidden = false;
    panel.classList.add("is-active");
    document.body.classList.add("form-open");
    document.getElementById("resetPassword").focus();
  });
  document.getElementById("cancelPasswordReset").addEventListener("click", closeResetPanel);
  document.getElementById("resetPasswordForm").addEventListener("submit", function (event) {
    event.preventDefault();
    if (!resettingUserId) return;
    var password = document.getElementById("resetPassword").value;
    api("POST", "/api/admin/users/" + resettingUserId + "/reset-password", { password: password }).then(function () {
      closeResetPanel();
      notify("Senha redefinida com sucesso.");
    }).catch(function (error) { notify(error.message, true); });
  });
  document.addEventListener("keydown", function (event) {
    if (event.key === "Escape" && resettingUserId) closeResetPanel();
    else if (event.key === "Escape" && editingUserId) cancelUserEdit();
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
