(function () {
  var params = new URLSearchParams(window.location.search);
  document.getElementById("loginError").hidden = !params.has("error");
  document.getElementById("logoutMessage").hidden = !params.has("logout");
  document.getElementById("registeredMessage").hidden = !params.has("registered");
  fetch("/api/auth/csrf", { credentials: "same-origin" })
    .then(function (response) {
      if (!response.ok) throw new Error("Não foi possível preparar o login");
      return response.json();
    })
    .then(function (csrf) {
      document.getElementById("csrfToken").value = csrf.token;
      document.getElementById("loginButton").disabled = false;
      document.getElementById("email").focus();
    })
    .catch(function () {
      document.getElementById("loginError").hidden = false;
      document.getElementById("loginError").textContent = "Não foi possível conectar ao servidor. Atualize a página e tente novamente.";
    });
})();
