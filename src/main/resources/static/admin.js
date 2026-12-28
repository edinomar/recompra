(function () {
  var csrf;
  var message = document.getElementById("adminMessage");
  var usersById = {};
  var editingUserId = null;
  var resettingUserId = null;
  var plansById = {};
  var editingPlanId = null;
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
    return Promise.all([api("GET", "/api/admin/pharmacies"), api("GET", "/api/admin/users"), api("GET", "/api/admin/billing/plans"), api("GET", "/api/admin/billing/overview"), api("GET", "/api/admin/billing/webhook-events")]).then(function (result) {
      usersById = {};
      result[1].forEach(function (user) { usersById[user.id] = user; });
      var select = document.getElementById("userPharmacy");
      var previous = select.value;
      select.innerHTML = '<option value="">Selecione uma farmácia</option>' + result[0].map(function (p) {
        return '<option value="' + p.id + '">' + escapeHtml(p.name) + '</option>';
      }).join("");
      if (result[0].some(function (p) { return p.id === previous; })) select.value = previous;
      var usersByPharmacy = {};
      result[1].forEach(function (user) {
        if (user.pharmacyId == null) return;
        var pharmacyKey = String(user.pharmacyId);
        if (!usersByPharmacy[pharmacyKey]) usersByPharmacy[pharmacyKey] = [];
        usersByPharmacy[pharmacyKey].push(user);
      });
      document.getElementById("pharmacyList").innerHTML = result[0].length ? result[0].map(function (p) {
        var linkedUsers = usersByPharmacy[String(p.id)] || [];
        var linkedUserHtml = linkedUsers.length ? linkedUsers.map(function (user) {
          return '<span>' + escapeHtml(user.name) + ' &middot; ' + escapeHtml(user.email) + '</span>';
        }).join("") : '<span class="muted">Nenhum usuário vinculado</span>';
        return '<div class="admin-list-row admin-pharmacy-row"><b>' + escapeHtml(p.name) + '</b><small>' + linkedUsers.length + ' usuário(s) vinculado(s)</small><div class="admin-linked-users">' + linkedUserHtml + '</div></div>';
      }).join("") : '<p class="muted">Nenhuma farmácia cadastrada.</p>';
      document.getElementById("userList").innerHTML = result[1].length ? result[1].map(function (u) {
        var role = u.role === "SYSTEM_ADMIN" ? "Administrador do sistema" : (u.role === "PHARMACY_ADMIN" ? "Administrador da farmácia" : "Usuário da farmácia");
        var actions = '<div class="admin-row-actions">' +
          (u.role === "SYSTEM_ADMIN" ? "" : '<button type="button" data-action="edit" data-user-id="' + u.id + '">Editar</button>') +
          '<button type="button" data-action="reset" data-user-id="' + u.id + '">Redefinir senha</button></div>';
        return '<div class="admin-list-row"><b>' + escapeHtml(u.name) + '</b><span>' + escapeHtml(u.email) + '</span><small>' + escapeHtml(u.pharmacyName || "Sistema") + ' &middot; ' + role + ' &middot; ' + (u.enabled ? "Ativo" : "Desativado") + '</small>' + actions + '</div>';
      }).join("") : '<p class="muted">Nenhum usuario cadastrado.</p>';
      plansById = {};
      result[2].forEach(function (plan) { plansById[plan.id] = plan; });
      document.getElementById("planList").innerHTML = result[2].length ? result[2].map(function (plan) {
        return '<div class="admin-list-row"><b>' + escapeHtml(plan.name) + ' · R$ ' + escapeHtml(plan.monthlyPrice) + '/mês</b>' +
          '<span>' + escapeHtml(plan.category) + ' · ' + (plan.active ? "Ativo" : "Inativo") + ' · teste ' + plan.trialDays + ' dias</span>' +
          '<small>' + escapeHtml((plan.features || []).join(" · ") || "Sem recursos descritos") + '</small>' +
          '<div class="admin-row-actions"><button type="button" data-plan-action="edit" data-plan-id="' + plan.id + '">Editar</button></div></div>';
      }).join("") : '<p class="muted">Nenhum plano cadastrado.</p>';
      var overview = result[3];
      document.getElementById("billingOverview").innerHTML = [
        ["MRR estimado", overview.mrr, true], ["Recebido bruto", overview.totalReceived, true], ["Taxas", overview.totalFees, true], ["Recebido líquido", overview.totalNet, true],
        ["Assinaturas ativas", overview.active, false], ["Em teste", overview.trial, false], ["Pendentes", overview.pending, false], ["Em atraso", overview.overdue, false],
        ["Canceladas", overview.canceled, false], ["Inadimplência", overview.delinquencyRate + "%", false]
      ].map(function (item) { return '<div class="admin-list-row"><small>' + escapeHtml(item[0]) + '</small><b>' + (item[2] ? "R$ " + escapeHtml(Number(item[1]).toLocaleString("pt-BR", { minimumFractionDigits: 2 })) : escapeHtml(item[1])) + '</b></div>'; }).join("");
      document.getElementById("billingWebhookEvents").innerHTML = result[4].length ? result[4].map(function (event) {
        return '<div class="admin-list-row"><b>' + escapeHtml(event.eventType) + ' · ' + escapeHtml(event.processingStatus) + '</b><small>Recurso ' + escapeHtml(event.resourceId || "—") + ' · tentativas ' + event.attempts + '</small>' +
          (event.lastError ? '<small>' + escapeHtml(event.lastError) + '</small>' : '') +
          (event.processingStatus === "FAILED" ? '<div class="admin-row-actions"><button type="button" data-retry-webhook="' + event.id + '">Reprocessar</button></div>' : '') + '</div>';
      }).join("") : '<p class="muted">Nenhum evento recebido.</p>';
    });
  }
  function escapeHtml(value) {
    return String(value).replace(/[&<>"']/g, function (c) { return { "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c]; });
  }
  function selectAdminTab(name, moveFocus) {
    var selected = document.querySelector('[data-admin-tab="' + name + '"]');
    document.querySelectorAll("[data-admin-tab]").forEach(function (tab) {
      var active = tab === selected;
      tab.classList.toggle("is-active", active);
      tab.setAttribute("aria-selected", String(active));
      tab.tabIndex = active ? 0 : -1;
    });
    document.getElementById(selected.getAttribute("aria-controls")).hidden = false;
    document.querySelectorAll(".admin-tab-panel").forEach(function (panel) {
      if (panel.id !== selected.getAttribute("aria-controls")) panel.hidden = true;
    });
    if (moveFocus && selected) selected.focus();
  }
  document.querySelectorAll("[data-admin-tab]").forEach(function (tab) {
    tab.addEventListener("click", function () { selectAdminTab(tab.getAttribute("data-admin-tab"), false); });
    tab.addEventListener("keydown", function (event) {
      var tabs = Array.prototype.slice.call(document.querySelectorAll("[data-admin-tab]"));
      var index = tabs.indexOf(tab);
      if (event.key === "ArrowRight" || event.key === "ArrowDown") index = (index + 1) % tabs.length;
      else if (event.key === "ArrowLeft" || event.key === "ArrowUp") index = (index + tabs.length - 1) % tabs.length;
      else if (event.key === "Home") index = 0;
      else if (event.key === "End") index = tabs.length - 1;
      else return;
      event.preventDefault();
      selectAdminTab(tabs[index].getAttribute("data-admin-tab"), true);
    });
  });
  document.getElementById("pharmacyForm").addEventListener("submit", function (event) {
    event.preventDefault();
    var name = document.getElementById("pharmacyName").value.trim();
    api("POST", "/api/admin/pharmacies", { name: name }).then(function () {
      event.target.reset(); notify("Farmácia cadastrada."); return load();
    }).catch(function (error) { notify(error.message, true); });
  });
  document.getElementById("billingWebhookEvents").addEventListener("click", function (event) {
    var button = event.target.closest("button[data-retry-webhook]");
    if (!button) return;
    api("POST", "/api/admin/billing/webhook-events/" + button.getAttribute("data-retry-webhook") + "/retry", {})
      .then(function (result) { notify(result.processed ? "Evento processado." : "Reprocessamento falhou; consulte o detalhe do evento.", !result.processed); return load(); })
      .catch(function (error) { notify(error.message, true); });
  });
  function resetPlanForm() {
    editingPlanId = null;
    document.getElementById("planForm").reset();
    document.getElementById("planCategory").value = "STANDARD";
    document.getElementById("planTrial").value = "0";
    document.getElementById("planActive").checked = true;
    document.getElementById("planFormTitle").textContent = "Cadastrar plano";
    document.getElementById("planSubmit").textContent = "Criar plano";
    document.getElementById("cancelPlanEdit").hidden = true;
  }
  document.getElementById("planList").addEventListener("click", function (event) {
    var button = event.target.closest("button[data-plan-action='edit']");
    if (!button) return;
    var plan = plansById[button.getAttribute("data-plan-id")];
    if (!plan) return;
    editingPlanId = plan.id;
    document.getElementById("planName").value = plan.name;
    document.getElementById("planDescription").value = plan.description || "";
    document.getElementById("planCategory").value = plan.category;
    document.getElementById("planMonthly").value = plan.monthlyPrice;
    document.getElementById("planAnnual").value = plan.annualPrice == null ? "" : plan.annualPrice;
    document.getElementById("planUsers").value = plan.maxUsers == null ? "" : plan.maxUsers;
    document.getElementById("planClients").value = plan.maxClients == null ? "" : plan.maxClients;
    document.getElementById("planTrial").value = plan.trialDays;
    document.getElementById("planFeatures").value = (plan.features || []).join("\n");
    document.getElementById("planActive").checked = plan.active;
    document.getElementById("planFormTitle").textContent = "Editar plano";
    document.getElementById("planSubmit").textContent = "Salvar alterações";
    document.getElementById("cancelPlanEdit").hidden = false;
    document.getElementById("planFormPanel").scrollIntoView({ behavior: "smooth", block: "start" });
  });
  document.getElementById("cancelPlanEdit").addEventListener("click", resetPlanForm);
  document.getElementById("planForm").addEventListener("submit", function (event) {
    event.preventDefault();
    var request = {
      name: document.getElementById("planName").value.trim(),
      description: document.getElementById("planDescription").value.trim() || null,
      category: document.getElementById("planCategory").value.trim(),
      monthlyPrice: document.getElementById("planMonthly").value,
      annualPrice: document.getElementById("planAnnual").value || null,
      maxUsers: document.getElementById("planUsers").value || null,
      maxClients: document.getElementById("planClients").value || null,
      trialDays: Number(document.getElementById("planTrial").value),
      features: document.getElementById("planFeatures").value.split(/\r?\n/).map(function (v) { return v.trim(); }).filter(Boolean),
      active: document.getElementById("planActive").checked
    };
    var url = "/api/admin/billing/plans" + (editingPlanId ? "/" + editingPlanId : "");
    api(editingPlanId ? "PUT" : "POST", url, request).then(function () {
      resetPlanForm(); notify("Plano salvo."); return load();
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
      notify(wasEditing ? "Usuário atualizado." : "Usuário criado. Passe a senha inicial por um canal seguro.");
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
