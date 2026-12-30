(function () {
  var subscriptionId = new URLSearchParams(window.location.search).get("subscriptionId");
  var message = document.getElementById("simulationMessage");
  var buttons = [document.getElementById("approvePayment"), document.getElementById("rejectPayment")];
  function show(text, success) {
    message.textContent = text;
    message.hidden = false;
    if (success) message.classList.add("success"); else message.classList.remove("success");
  }
  function simulate(approved) {
    if (!subscriptionId) { show("Não foi possível identificar a assinatura.", false); return; }
    buttons.forEach(function (button) { button.disabled = true; });
    fetch("/api/auth/csrf", { credentials: "same-origin" })
      .then(function (response) { if (!response.ok) throw new Error("Não foi possível conectar ao servidor."); return response.json(); })
      .then(function (csrf) {
        return fetch("/api/billing/mock-payment", {
          method: "POST", credentials: "same-origin",
          headers: { "Content-Type": "application/json", "Accept": "application/json", [csrf.headerName]: csrf.token },
          body: JSON.stringify({ subscriptionId: subscriptionId, approved: approved })
        });
      })
      .then(function (response) {
        if (!response.ok) return response.json().then(function (body) { throw new Error(body.detail || body.message || "Não foi possível simular o pagamento."); });
        show(approved ? "Pagamento aprovado na simulação." : "Pagamento recusado na simulação.", approved);
        window.setTimeout(function () { window.location.assign("/"); }, 1000);
      })
      .catch(function (error) { show(error.message, false); buttons.forEach(function (button) { button.disabled = false; }); });
  }
  buttons[0].addEventListener("click", function () { simulate(true); });
  buttons[1].addEventListener("click", function () { simulate(false); });
})();
