(function () {
  "use strict";
  var reduceMotion = window.matchMedia("(prefers-reduced-motion: reduce)").matches;

  /* Animated counters */
  document.querySelectorAll("[data-count]").forEach(function (el) {
    var target = parseInt(el.textContent.replace(/[^0-9]/g, ""), 10);
    if (isNaN(target) || reduceMotion || target <= 0) { return; }
    var start = null, duration = 900;
    function step(ts) {
      if (!start) start = ts;
      var p = Math.min((ts - start) / duration, 1);
      el.textContent = Math.round(target * (1 - Math.pow(1 - p, 3))).toLocaleString("en-IN");
      if (p < 1) requestAnimationFrame(step);
    }
    requestAnimationFrame(step);
  });

  /* Active navigation / sidebar highlighting */
  var path = window.location.pathname;
  document.querySelectorAll("[data-nav], .sidebar a").forEach(function (a) {
    var href;
    try { href = new URL(a.getAttribute("href"), window.location.origin).pathname; } catch (e) { return; }
    if (href === path || (href !== "/" && path.indexOf(href + "/") === 0)) {
      a.classList.add("active");
      if (a.hasAttribute("data-nav")) { a.setAttribute("aria-current", "page"); }
    }
  });

  /* Reveal on scroll (visible immediately when motion is reduced or unsupported) */
  var revealEls = document.querySelectorAll("[data-reveal]");
  if (reduceMotion || !("IntersectionObserver" in window)) {
    revealEls.forEach(function (el) { el.classList.add("revealed"); });
  } else {
    var io = new IntersectionObserver(function (entries) {
      entries.forEach(function (entry) {
        if (entry.isIntersecting) { entry.target.classList.add("revealed"); io.unobserve(entry.target); }
      });
    }, { threshold: 0.08 });
    revealEls.forEach(function (el) { io.observe(el); });
  }

  /* File inputs: show selected filename + size + status next to the input */
  document.querySelectorAll("[data-file-preview]").forEach(function (input) {
    input.addEventListener("change", function () {
      var target = input.parentElement.querySelector("[data-file-preview-status]");
      if (!target) return;
      var file = input.files && input.files[0];
      if (!file) {
        target.textContent = "No file selected";
        return;
      }
      var kb = Math.max(1, Math.round(file.size / 1024));
      target.textContent = file.name + " · " + kb + " KB · ready to upload";
    });
  });

  /* Shared confirm dialog for destructive / consequential forms: <form data-confirm="..."> */
  var pendingForm = null;
  var modalEl = document.getElementById("esConfirmModal");
  var modalText = document.getElementById("esConfirmText");
  var modalYes = document.getElementById("esConfirmYes");
  function canUseModal() { return modalEl && modalText && window.bootstrap && bootstrap.Modal; }

  document.addEventListener("submit", function (event) {
    var form = event.target;
    if (!(form instanceof HTMLFormElement) || !form.hasAttribute("data-confirm") || form.dataset.confirmed === "true") { return; }
    event.preventDefault();
    var message = form.getAttribute("data-confirm") || "Are you sure?";
    if (canUseModal()) {
      pendingForm = form;
      modalText.textContent = message;
      bootstrap.Modal.getOrCreateInstance(modalEl).show();
    } else if (window.confirm(message)) {
      form.dataset.confirmed = "true";
      form.submit();
    }
  }, true);

  if (modalYes) {
    modalYes.addEventListener("click", function () {
      if (modalEl && window.bootstrap && bootstrap.Modal) {
        bootstrap.Modal.getOrCreateInstance(modalEl).hide();
      }
      if (pendingForm) {
        var f = pendingForm;
        pendingForm = null;
        f.dataset.confirmed = "true";
        f.submit();
      }
    });
  }
})();
