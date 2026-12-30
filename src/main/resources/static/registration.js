(function () {
  var form = document.getElementById("registerForm");
  var button = document.getElementById("registerButton");
  var message = document.getElementById("registerMessage");

  function showMessage(text, success) {
    message.textContent = text;
    message.className = "register-alert visible" + (success ? " success" : "");
  }

  form.addEventListener("submit", function (event) {
    event.preventDefault();
    if (form.password.value !== form.passwordConfirm.value) {
      showMessage("As senhas não coincidem.", false);
      form.passwordConfirm.focus();
      return;
    }

    button.disabled = true;
    button.textContent = "Criando conta…";
    fetch("/api/auth/csrf", { credentials: "same-origin" })
      .then(function (response) {
        if (!response.ok) throw new Error("Não foi possível preparar o cadastro. Atualize a página e tente novamente.");
        return response.json();
      })
      .then(function (csrf) {
        return fetch("/api/public/registration", {
          method: "POST",
          credentials: "same-origin",
          headers: { "Content-Type": "application/json", "Accept": "application/json", [csrf.headerName]: csrf.token },
          body: JSON.stringify({
            pharmacyName: form.pharmacyName.value.trim(),
            name: form.name.value.trim(),
            email: form.email.value.trim(),
            password: form.password.value
          })
        });
      })
      .then(function (response) {
        return response.text().then(function (body) {
          var data = null;
          try { data = body ? JSON.parse(body) : null; } catch (ignore) {}
          if (!response.ok) throw new Error(data && (data.detail || data.message) || "Não foi possível criar a conta.");
          form.reset();
          form.hidden = true;
          showMessage("Conta criada. Enviamos um link para confirmar seu e-mail antes do primeiro acesso.", true);
          button.disabled = true;
          window.setTimeout(function () { window.location.assign("/login.html?registered=1"); }, 4000);
        });
      })
      .catch(function (error) {
        showMessage(error.message, false);
        button.disabled = false;
        button.textContent = "Criar conta";
      });
  });
})();
