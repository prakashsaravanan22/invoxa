const app = document.querySelector("#app");
const authPanel = document.querySelector("#auth-panel");
const state = {
  config: null,
  user: null,
  page: "shop",
  cart: null,
  otpPhone: "",
  search: "",
  category: "",
  pageNumber: 0,
  highlightOrder: new URLSearchParams(window.location.search).get("order"),
};
const currency = new Intl.NumberFormat("en-IN", { style: "currency", currency: "INR" });

async function request(path, options = {}) {
  const method = options.method || "GET";
  const headers = { Accept: "application/json", ...(options.headers || {}) };
  if (options.body !== undefined) headers["Content-Type"] = "application/json";
  if (!["GET", "HEAD", "OPTIONS"].includes(method)) {
    const csrf = await fetch("/api/auth/csrf", { credentials: "same-origin" });
    if (!csrf.ok) throw new Error("Unable to start a secure request. Reload and try again.");
    headers["X-XSRF-TOKEN"] = (await csrf.json()).token;
  }
  const response = await fetch(path, { ...options, method, headers, credentials: "same-origin" });
  const contentType = response.headers.get("content-type") || "";
  const result = contentType.includes("json") ? await response.json() : null;
  if (!response.ok) throw new Error(result?.detail || result?.message || `Request failed (${response.status})`);
  return result;
}

function node(tag, className, text) {
  const element = document.createElement(tag);
  if (className) element.className = className;
  if (text !== undefined && text !== null) element.textContent = text;
  return element;
}

function button(text, className, action) {
  const element = node("button", `button ${className}`, text);
  element.type = "button";
  element.addEventListener("click", action);
  return element;
}

function field(labelText, name, type = "text", value = "", required = true) {
  const wrapper = node("div", "field");
  const label = node("label", "", labelText);
  label.htmlFor = name;
  const input = type === "textarea" ? node("textarea") : node("input");
  input.id = name;
  input.name = name;
  if (type !== "textarea") input.type = type;
  input.value = value ?? "";
  input.required = required;
  wrapper.append(label, input);
  return wrapper;
}

function selectField(labelText, name, choices, selected = "") {
  const wrapper = node("div", "field");
  const label = node("label", "", labelText);
  label.htmlFor = name;
  const select = node("select");
  select.id = name;
  select.name = name;
  for (const [value, text] of choices) {
    const option = node("option", "", text);
    option.value = value;
    option.selected = value === selected;
    select.append(option);
  }
  wrapper.append(label, select);
  return wrapper;
}

function notice(message) {
  const element = node("div", "notice", message);
  document.body.append(element);
  window.setTimeout(() => element.remove(), 3500);
}

function setBusy(form, busy) {
  const submit = form.querySelector('[type="submit"]');
  if (submit) submit.disabled = busy;
}

async function guarded(action) {
  try {
    await action();
  } catch (error) {
    notice(error.message || "Something went wrong.");
  }
}

async function loadConfig() {
  state.config = await request("/api/config");
  document.title = `${state.config.appName} — Shop`;
  document.querySelector("#brand-name").textContent = state.config.appName;
  document.querySelector("#brand-logo").src = state.config.logoUrl || "/logo.svg";
  const org = state.config.orgName || state.config.appName;
  document.querySelector("#footer-org").textContent = org;
  const contact = [state.config.phone, state.config.email].filter(Boolean).join(" · ");
  document.querySelector("#footer-contact").textContent = contact;
}

async function refreshUser() {
  try {
    state.user = await request("/api/auth/me");
  } catch {
    state.user = null;
  }
  updateHeader();
}

function updateHeader() {
  const loggedIn = Boolean(state.user);
  document.querySelector("#auth-button").classList.toggle("hidden", loggedIn);
  document.querySelector("#logout-button").classList.toggle("hidden", !loggedIn);
  document.querySelector("#user-label").textContent = loggedIn ? `Hi, ${state.user.displayName}` : "";
  document.querySelectorAll(".customer-link").forEach(el => el.classList.toggle("hidden", !loggedIn));
  const count = state.cart?.items?.reduce((sum, item) => sum + item.quantity, 0) || 0;
  document.querySelector("#cart-count").textContent = count;
}

function setPage(page) {
  state.page = page;
  document.querySelectorAll(".nav-link").forEach(link =>
    link.classList.toggle("active", link.dataset.page === page));
  guarded(render);
}

async function loadCart() {
  if (!state.user) {
    state.cart = null;
    updateHeader();
    return;
  }
  state.cart = await request("/api/cart");
  updateHeader();
}

function showAuth() {
  renderAuthPanel("phone");
  authPanel.classList.remove("hidden");
}

function renderAuthPanel(step) {
  authPanel.replaceChildren();
  authPanel.append(node("h2", "", "Sign in to continue"));
  if (step === "phone") {
    authPanel.append(node("p", "", "We'll send a one-time code to your phone number."));
    const form = node("form");
    form.append(field("Phone number", "otp-phone", "tel", state.otpPhone, true));
    form.querySelector("#otp-phone").placeholder = "9876543210";
    const error = node("p", "form-error");
    error.setAttribute("role", "alert");
    const submit = node("button", "button button-dark", "Send OTP");
    submit.type = "submit";
    form.append(error, submit);
    form.addEventListener("submit", async event => {
      event.preventDefault();
      setBusy(form, true);
      error.textContent = "";
      state.otpPhone = form.querySelector("#otp-phone").value.trim();
      try {
        await request("/api/auth/otp/request", {
          method: "POST", body: JSON.stringify({ phone: state.otpPhone }),
        });
        renderAuthPanel("code");
      } catch (cause) {
        error.textContent = cause.message;
        setBusy(form, false);
      }
    });
    authPanel.append(form);
    return;
  }
  authPanel.append(node("p", "", `Enter the code sent to ${state.otpPhone}.`));
  const form = node("form");
  form.append(field("OTP", "otp-code", "text", "", true));
  form.querySelector("#otp-code").inputMode = "numeric";
  form.querySelector("#otp-code").maxLength = 6;
  const error = node("p", "form-error");
  error.setAttribute("role", "alert");
  const submit = node("button", "button button-dark", "Verify & sign in");
  submit.type = "submit";
  form.append(error, submit);
  form.addEventListener("submit", async event => {
    event.preventDefault();
    setBusy(form, true);
    error.textContent = "";
    try {
      state.user = await request("/api/auth/otp/verify", {
        method: "POST",
        body: JSON.stringify({ phone: state.otpPhone, code: form.querySelector("#otp-code").value.trim() }),
      });
      authPanel.classList.add("hidden");
      if (state.highlightOrder) {
        state.page = "orders";
        document.querySelectorAll(".nav-link").forEach(link =>
          link.classList.toggle("active", link.dataset.page === "orders"));
      }
      await loadCart();
      updateHeader();
      await render();
      notice("You're signed in.");
    } catch (cause) {
      error.textContent = cause.message;
      setBusy(form, false);
    }
  });
  const resend = button("Resend OTP", "auth-switch", () => guarded(async () => {
    await request("/api/auth/otp/resend", {
      method: "POST", body: JSON.stringify({ phone: state.otpPhone }),
    });
    notice("A new code is on its way.");
  }));
  const back = button("Use a different number", "auth-switch", () => renderAuthPanel("phone"));
  authPanel.append(form, resend, back);
}

document.querySelector("#auth-button").addEventListener("click", () => {
  authPanel.classList.contains("hidden") ? showAuth() : authPanel.classList.add("hidden");
});
document.querySelector("#logout-button").addEventListener("click", () => guarded(async () => {
  await request("/api/auth/logout", { method: "POST" });
  state.user = null;
  state.cart = null;
  state.page = "shop";
  updateHeader();
  await render();
  notice("You have signed out.");
}));
document.querySelectorAll(".nav-link").forEach(link =>
  link.addEventListener("click", () => setPage(link.dataset.page)));
authPanel.addEventListener("click", event => event.stopPropagation());
document.addEventListener("click", event => {
  if (!authPanel.contains(event.target) && event.target.id !== "auth-button") {
    authPanel.classList.add("hidden");
  }
});

async function render() {
  app.replaceChildren();
  if (state.page === "shop") return renderShop();
  if (!state.user) {
    state.page = "shop";
    updateHeader();
    showAuth();
    return renderShop();
  }
  if (state.page === "cart") return renderCart();
  if (state.page === "orders") return renderOrders();
  if (state.page === "account") return renderAccount();
  state.page = "shop";
  return renderShop();
}

function pageHeading(eyebrow, title, detail) {
  const heading = node("div", "page-heading");
  const copy = node("div");
  copy.append(node("div", "eyebrow", eyebrow), node("h1", "page-title", title), node("p", "", detail));
  heading.append(copy);
  return heading;
}

function productImage(product) {
  const art = node("div", "product-art");
  if (product.imageUrl) {
    const img = node("img", "product-image");
    img.src = product.imageUrl;
    img.alt = product.name;
    art.append(img);
  } else {
    art.textContent = product.name.trim().charAt(0).toUpperCase();
  }
  return art;
}

async function renderShop() {
  const hero = node("section", "hero");
  const copy = node("div", "hero-copy");
  copy.append(node("div", "eyebrow", state.config?.orgName || "Welcome"));
  copy.append(node("h1", "", "Find the things you'll keep."));
  copy.append(node("p", "", "Browse the collection, add what you need, and request an invoice at checkout."));
  hero.append(copy);
  app.append(hero);

  const controls = node("section", "shop-controls");
  const search = node("input", "search-input");
  search.type = "search";
  search.placeholder = "Search products, SKU or category";
  search.value = state.search;
  search.addEventListener("input", event => {
    state.search = event.target.value;
    state.pageNumber = 0;
    clearTimeout(search._timer);
    search._timer = setTimeout(() => guarded(loadProducts), 250);
  });
  const category = node("select", "admin-select");
  const categories = await request("/api/products/categories");
  category.append(new Option("All categories", ""));
  categories.forEach(value => category.append(new Option(value, value)));
  category.value = state.category;
  category.addEventListener("change", event => {
    state.category = event.target.value;
    state.pageNumber = 0;
    guarded(loadProducts);
  });
  controls.append(search, category);
  app.append(controls);

  const heading = node("div", "section-heading");
  heading.append(node("h2", "", "The collection"), node("span", "section-note", "Tap any item to add it"));
  app.append(heading);
  const grid = node("section", "product-grid");
  grid.id = "collection";
  app.append(grid);
  const pager = node("div", "pager");
  app.append(pager);
  await loadProducts(grid, pager);
}

async function loadProducts(grid = document.querySelector("#collection"),
    pager = document.querySelector(".pager")) {
  grid.replaceChildren();
  const params = new URLSearchParams({
    page: String(state.pageNumber), size: "24",
  });
  if (state.search) params.set("search", state.search);
  if (state.category) params.set("category", state.category);
  const result = await request(`/api/products?${params}`);
  if (!result.items.length) {
    grid.append(node("div", "empty-state", "No products match your search."));
  }
  for (const product of result.items) {
    const card = node("article", "product-card");
    card.append(productImage(product));
    const details = node("div", "product-details");
    details.append(node("h3", "", product.name));
    details.append(node("p", "product-description", product.description));
    const meta = node("div", "product-meta");
    meta.append(node("span", "product-price", currency.format(product.price)));
    const add = button(product.stock > 0 ? "Add to cart" : "Sold out", "button-dark", () =>
      guarded(async () => {
        if (!state.user) return showAuth();
        const current = state.cart?.items.find(item => item.productId === product.id)?.quantity || 0;
        await request(`/api/cart/items/${product.id}`, {
          method: "PUT", body: JSON.stringify({ quantity: current + 1 }),
        });
        await loadCart();
        notice(`${product.name} added to your cart.`);
      }));
    add.disabled = product.stock < 1;
    meta.append(add);
    const label = [product.category, product.sku].filter(Boolean).join(" · ");
    details.append(meta, node("div", "stock-note",
      label ? `${label} · ${product.stock} available` : `${product.stock} available`));
    card.append(details);
    grid.append(card);
  }
  pager.replaceChildren();
  if (result.totalPages > 1) {
    const prev = button("Previous", "button-outline", () => {
      state.pageNumber = Math.max(0, state.pageNumber - 1);
      guarded(() => loadProducts());
    });
    prev.disabled = result.currentPage === 0;
    const info = node("span", "page-info", `Page ${result.currentPage + 1} of ${result.totalPages}`);
    const next = button("Next", "button-outline", () => {
      state.pageNumber = Math.min(result.totalPages - 1, state.pageNumber + 1);
      guarded(() => loadProducts());
    });
    next.disabled = result.currentPage >= result.totalPages - 1;
    pager.append(prev, info, next);
  }
}

async function renderCart() {
  await loadCart();
  app.append(pageHeading("Your selection", "Shopping cart", "Prices are final; GST is shown on your invoice."));
  if (!state.cart.items.length) {
    app.append(node("div", "empty-state", "Your cart is waiting for something good."));
    return;
  }
  const layout = node("div", "cart-layout");
  const items = node("section", "panel");
  for (const item of state.cart.items) {
    const row = node("div", "cart-row");
    const details = node("div");
    details.append(node("h3", "", item.name), node("p", "", `${currency.format(item.unitPrice)} each`));
    const quantity = node("input", "quantity-input");
    quantity.type = "number";
    quantity.min = "1";
    quantity.max = "999";
    quantity.value = item.quantity;
    quantity.addEventListener("change", () => guarded(async () => {
      await request(`/api/cart/items/${item.productId}`, {
        method: "PUT", body: JSON.stringify({ quantity: Number.parseInt(quantity.value, 10) }),
      });
      await render();
    }));
    const actions = node("div", "row-actions");
    actions.append(node("strong", "", currency.format(item.lineTotal)));
    actions.append(button("Remove", "button-outline", () => guarded(async () => {
      await request(`/api/cart/items/${item.productId}`, { method: "DELETE" });
      await render();
      updateHeader();
    })));
    row.append(details, quantity, actions);
    items.append(row);
  }
  const summary = node("aside", "panel summary-card");
  summary.append(node("h3", "", "Order summary"));
  const subtotal = node("div", "summary-line");
  subtotal.append(node("span", "", "Subtotal"), node("strong", "", currency.format(state.cart.subtotal)));
  const gstLine = node("div", "summary-line");
  gstLine.append(node("span", "", state.config?.gstEnabled ? "GST" : "GST (not applied)"),
    node("strong", "", currency.format(state.cart.taxTotal)));
  const total = node("div", "summary-line summary-total");
  total.append(node("span", "", "Payable"), node("strong", "", currency.format(state.cart.total)));
  summary.append(subtotal, gstLine, total);
  summary.append(field("Delivery address", "shipping-address", "textarea"));
  summary.append(field("Email for invoice copy (optional)", "invoice-email", "email", "", false));
  summary.append(button("Request invoice", "button-dark", () => guarded(async () => {
    const address = summary.querySelector("#shipping-address").value.trim();
    if (!address) throw new Error("Enter a delivery address to continue.");
    const order = await request("/api/orders", {
      method: "POST",
      headers: { "Idempotency-Key": crypto.randomUUID() },
      body: JSON.stringify({
        shippingAddress: address,
        invoiceEmail: summary.querySelector("#invoice-email").value.trim() || null,
      }),
    });
    await loadCart();
    state.highlightOrder = String(order.id);
    state.page = "orders";
    await render();
    notice(`Order #${order.id} placed. The invoice will be shared shortly.`);
  })));
  summary.append(node("p", "stock-note", "Payment is handled manually after you receive the invoice."));
  layout.append(items, summary);
  app.append(layout);
}

function orderCard(order) {
  const card = node("article", "panel order-card");
  const top = node("div", "order-top");
  const title = node("div");
  title.append(node("h3", "", `Order #${order.id}`));
  title.append(node("div", "order-meta", new Date(order.createdAt).toLocaleString()));
  top.append(title, node("span", "status-pill", order.status.replaceAll("_", " ")));
  card.append(top);
  card.append(node("div", "order-meta", `Ship to: ${order.shippingAddress}`));
  const lines = node("ul", "order-lines");
  for (const item of order.items) {
    const line = node("li");
    const label = `${item.productName} × ${item.quantity}`
      + (item.gstPercent > 0 ? ` · GST ${item.gstPercent}%` : "");
    line.append(node("span", "", label));
    line.append(node("strong", "", currency.format(item.lineTotal)));
    lines.append(line);
  }
  card.append(lines);
  const total = node("div", "order-total");
  total.append(node("span", "", "Order total"), node("strong", "", currency.format(order.total)));
  card.append(total);
  if (order.invoiceNumber) {
    card.append(button(`Download ${order.invoiceNumber}`, "button-outline", () =>
      window.open(`/api/orders/${order.id}/invoice`, "_blank")));
  } else {
    card.append(node("p", "stock-note", "Invoice will be shared by the store shortly."));
  }
  if (state.highlightOrder === String(order.id)) card.classList.add("highlight-order");
  return card;
}

async function renderOrders() {
  const orders = await request("/api/orders");
  app.append(pageHeading("Your account", "Order history", "Download invoices and track manual payment status."));
  if (!orders.length) {
    app.append(node("div", "empty-state", "No orders yet. Your next favourite is waiting in the shop."));
    return;
  }
  for (const order of orders) app.append(orderCard(order));
}

async function renderAccount() {
  const account = await request("/api/auth/me");
  app.append(pageHeading("Your details", "Account settings", "Update how the store addresses you."));
  const panel = node("section", "panel form-card");
  const form = node("form");
  form.append(field("Display name", "profile-name", "text", account.displayName));
  form.append(field("Email for invoice copy", "profile-email", "email", account.email || "", false));
  form.append(node("p", "form-help", `Signed in as ${account.phone}`));
  const error = node("p", "form-error");
  const submit = node("button", "button button-dark", "Save changes");
  submit.type = "submit";
  form.append(error, submit);
  form.addEventListener("submit", async event => {
    event.preventDefault();
    setBusy(form, true);
    error.textContent = "";
    try {
      state.user = await request("/api/auth/me", { method: "PUT", body: JSON.stringify({
        displayName: form.querySelector("#profile-name").value.trim(),
        email: form.querySelector("#profile-email").value.trim() || null,
      }) });
      updateHeader();
      notice("Account updated.");
      await render();
    } catch (cause) {
      error.textContent = cause.message;
      setBusy(form, false);
    }
  });
  panel.append(form);
  app.append(panel);
}

(async function init() {
  try {
    await loadConfig();
    await refreshUser();
    if (state.user) await loadCart();
    await render();
  } catch (error) {
    app.replaceChildren(node("div", "empty-state", `Unable to load the store: ${error.message}`));
  }
})();
