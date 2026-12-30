(function () {
  var token = new URLSearchParams(window.location.search).get("token");
  var button = document.getElementById("confirmButton");
  var message = document.getElementById("actionMessage");
  function show(text, success) {
    message.textContent = text;
    message.hidden = false;
    if (success) message.classList.add("success");
  }
  button.addEventListener("click", function () {
    if (!token) { show("Link inválido ou incompleto. Solicite um novo cadastro.", false); return; }
    button.disabled = true;
    fetch("/api/auth/csrf", { credentials: "same-origin" })
      .then(function (response) { if (!response.ok) throw new Error("Não foi possível conectar ao servidor."); return response.json(); })
      .then(function (csrf) {
        return fetch("/api/public/registration/verify", {
          method: "POST", credentials: "same-origin",
          headers: { "Content-Type": "application/json", "Accept": "application/json", [csrf.headerName]: csrf.token },
          body: JSON.stringify({ token: token })
        });
      })
      .then(function (response) { return response.json().then(function (body) { if (!response.ok) throw new Error(body.detail || "Link inválido ou expirado."); show(body.message, true); button.hidden = true; }); })
      .catch(function (error) { show(error.message, false); button.disabled = false; });
  });
})();
