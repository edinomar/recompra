(function () {
  var token = new URLSearchParams(window.location.search).get("token");
  var requestForm = document.getElementById("resetRequestForm");
  var confirmForm = document.getElementById("resetConfirmForm");
  var message = document.getElementById("actionMessage");
  if (token) {
    requestForm.hidden = true;
    confirmForm.hidden = false;
    document.getElementById("pageCopy").textContent = "Escolha uma nova senha para sua conta.";
  }
  function show(text, success) {
    message.textContent = text;
    message.hidden = false;
    if (success) message.classList.add("success"); else message.classList.remove("success");
  }
  function post(path, payload) {
    return fetch("/api/auth/csrf", { credentials: "same-origin" })
      .then(function (response) { if (!response.ok) throw new Error("Não foi possível conectar ao servidor."); return response.json(); })
      .then(function (csrf) {
        return fetch(path, { method: "POST", credentials: "same-origin",
          headers: { "Content-Type": "application/json", "Accept": "application/json", [csrf.headerName]: csrf.token },
          body: JSON.stringify(payload) });
      })
      .then(function (response) { return response.json().then(function (body) { if (!response.ok) throw new Error(body.detail || "Não foi possível concluir a solicitação."); return body; }); });
  }
  requestForm.addEventListener("submit", function (event) {
    event.preventDefault();
    var button = document.getElementById("requestButton");
    button.disabled = true;
    post("/api/public/password-reset/request", { email: requestForm.email.value.trim() })
      .then(function (body) { show(body.message, true); })
      .catch(function (error) { show(error.message, false); button.disabled = false; });
  });
  confirmForm.addEventListener("submit", function (event) {
    event.preventDefault();
    var password = confirmForm.password.value;
    if (password !== confirmForm.passwordConfirm.value) { show("As senhas não coincidem.", false); confirmForm.passwordConfirm.focus(); return; }
    var button = document.getElementById("confirmButton");
    button.disabled = true;
    post("/api/public/password-reset/confirm", { token: token, password: password })
      .then(function (body) { show(body.message, true); confirmForm.hidden = true; })
      .catch(function (error) { show(error.message, false); button.disabled = false; });
  });
})();
