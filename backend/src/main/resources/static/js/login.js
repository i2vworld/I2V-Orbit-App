(function () {
  var input = document.getElementById('password');
  var toggle = document.querySelector('.login-password-toggle');
  var form = document.querySelector('.login-form');
  var button = document.querySelector('.login-button');

  if (toggle && input) {
    toggle.addEventListener('click', function () {
      var showing = input.getAttribute('type') === 'text';
      input.setAttribute('type', showing ? 'password' : 'text');
      toggle.textContent = showing ? 'Show' : 'Hide';
      toggle.setAttribute('aria-label', showing ? 'Show password' : 'Hide password');
      toggle.setAttribute('aria-pressed', String(!showing));
      input.focus();
    });
  }

  if (form && button) {
    form.addEventListener('submit', function () {
      button.disabled = true;
      button.textContent = 'Signing in...';
    });
  }
})();
