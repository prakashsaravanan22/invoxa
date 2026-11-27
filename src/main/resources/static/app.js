const app = document.querySelector("#app");
const authPanel = document.querySelector("#auth-panel");
const state = { user: null, page: "shop", authMode: "login", adminTab: "products", cart: null };
const currency = new Intl.NumberFormat("en-IN", { style: "currency", currency: "INR" });

async function request(path, options = {}) {
  const method = options.method || "GET";
  const headers = { Accept: "application/json", ...(options.headers || {}) };
  if (options.body !== undefined) headers["Content-Type"] = "application/json";
  if (!["GET", "HEAD", "OPTIONS"].includes(method)) {
    const csrf = await fetch("/api/auth/csrf", { credentials: "same-origin" });
    if (!csrf.ok) throw new Error("Unable to start a secure request. Reload the page and try again.");
    headers["X-XSRF-TOKEN"] = (await csrf.json()).token;
  }
  const response = await fetch(path, {
    ...options,
    method,
    headers,
    credentials: "same-origin",
  });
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

function selectField(labelText, name, choices, selected) {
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
  document.querySelectorAll(".customer-link").forEach(element => element.classList.toggle("hidden", !loggedIn));
  document.querySelectorAll(".admin-link").forEach(element =>
    element.classList.toggle("hidden", state.user?.role !== "ADMIN"));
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

function showAuth(mode = "login") {
  state.authMode = mode;
  renderAuthPanel();
  authPanel.classList.remove("hidden");
}

function renderAuthPanel() {
  authPanel.replaceChildren();
  const register = state.authMode === "register";
  authPanel.append(node("h2", "", register ? "Create your account" : "Welcome back"));
  authPanel.append(node("p", "", register ? "A few details and you're ready to shop." : "Sign in to continue to your account."));
  const form = node("form");
  if (register) form.append(field("Your name", "auth-name"));
  form.append(field("Email address", "auth-email", "email"));
  form.append(field("Password", "auth-password", "password"));
  form.querySelector("#auth-password").minLength = 8;
  const error = node("p", "form-error");
  error.setAttribute("role", "alert");
  const submit = node("button", "button button-dark", register ? "Create account" : "Sign in");
  submit.type = "submit";
  form.append(error, submit);
  form.addEventListener("submit", async event => {
    event.preventDefault();
    setBusy(form, true);
    error.textContent = "";
    const data = Object.fromEntries(new FormData(form));
    try {
      if (register) {
        const email = data["auth-email"];
        await request("/api/auth/register", { method: "POST", body: JSON.stringify({
          email, password: data["auth-password"], displayName: data["auth-name"],
        }) });
        showVerificationSent(email);
        return;
      }
      state.user = await request("/api/auth/login", { method: "POST", body: JSON.stringify({
        email: data["auth-email"], password: data["auth-password"],
      }) });
      authPanel.classList.add("hidden");
      await loadCart();
      updateHeader();
      await render();
      notice("You're signed in.");
    } catch (cause) {
      error.textContent = cause.message;
      setBusy(form, false);
    }
  });
  const switcher = node("button", "auth-switch", register ? "Already have an account? Sign in" : "New here? Create an account");
  switcher.type = "button";
  switcher.addEventListener("click", () => showAuth(register ? "login" : "register"));
  authPanel.append(form, switcher);
}

function showVerificationSent(email) {
  authPanel.replaceChildren();
  authPanel.append(node("h2", "", "Check your inbox"));
  authPanel.append(node("p", "", `We sent a verification link to ${email}. Open it to activate your account.`));
  const help = node("p", "form-help", "Didn't get it? Check your spam folder or send another link.");
  const resend = button("Resend verification email", "button-outline", () => guarded(async () => {
    await request("/api/auth/resend-verification", {
      method: "POST", body: JSON.stringify({ email }),
    });
    notice("A new verification link is on its way.");
  }));
  const back = button("Back to sign in", "auth-switch", () => showAuth("login"));
  authPanel.append(help, resend, back);
  authPanel.classList.remove("hidden");
}

async function renderVerifyPage() {
  const token = new URLSearchParams(window.location.search).get("token");
  app.replaceChildren();
  const card = node("section", "panel verification-card");
  card.append(node("div", "eyebrow", "Email verification"));
  card.append(node("h1", "page-title", "Confirming your email"));
  const status = node("p", "", "Please wait while we confirm your address.");
  card.append(status);
  app.append(card);
  if (!token) {
    status.textContent = "This verification link is missing its token.";
    return;
  }
  try {
    await request("/api/auth/verify-email", { method: "POST", body: JSON.stringify({ token }) });
    status.textContent = "Your email is verified. You can sign in now.";
    const goToSignIn = button("Go to sign in", "button-dark", () => {
      window.history.pushState({}, "", "/");
      showAuth("login");
      return render();
    });
    goToSignIn.addEventListener("click", event => event.stopPropagation());
    card.append(goToSignIn);
  } catch (error) {
    status.textContent = error.message;
    const createAccount = button("Create a new account", "button-outline", () => {
      window.history.pushState({}, "", "/");
      showAuth("register");
      return render();
    });
    createAccount.addEventListener("click", event => event.stopPropagation());
    card.append(createAccount);
  }
}

document.querySelector("#auth-button").addEventListener("click", () => {
  authPanel.classList.contains("hidden") ? showAuth("login") : authPanel.classList.add("hidden");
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
  if (!authPanel.contains(event.target) && event.target.id !== "auth-button") authPanel.classList.add("hidden");
});

async function render() {
  app.replaceChildren();
  if (state.page === "shop") return renderShop();
  if (!state.user) {
    state.page = "shop";
    updateHeader();
    showAuth("login");
    return renderShop();
  }
  if (state.page === "cart") return renderCart();
  if (state.page === "orders") return renderOrders();
  if (state.page === "account") return renderAccount();
  if (state.page === "admin" && state.user.role === "ADMIN") return renderAdmin();
  state.page = "shop";
  return renderShop();
}

async function renderShop() {
  const hero = node("section", "hero");
  const copy = node("div", "hero-copy");
  copy.append(node("div", "eyebrow", "A little more intentional"));
  copy.append(node("h1", "", "Find the things you'll keep."));
  copy.append(node("p", "", "Thoughtful everyday essentials, chosen for their craft, usefulness and lasting quality."));
  copy.append(button("Explore the collection", "button-dark", () =>
    document.querySelector("#collection").scrollIntoView({ behavior: "smooth" })));
  hero.append(copy);
  app.append(hero);
  const heading = node("div", "section-heading");
  const title = node("div");
  title.append(node("div", "eyebrow", "The edit"));
  title.append(node("h2", "", "Considered essentials"));
  heading.append(title, node("span", "section-note", "Made for everyday living"));
  app.append(heading);
  const grid = node("section", "product-grid");
  grid.id = "collection";
  app.append(grid);
  try {
    const products = await request("/api/products");
    if (!products.length) {
      grid.append(node("div", "empty-state", "Our collection is being curated. Check back soon."));
      return;
    }
    for (const product of products) {
      const card = node("article", "product-card");
      card.append(node("div", "product-art", product.name.trim().charAt(0).toUpperCase()));
      const details = node("div", "product-details");
      details.append(node("h3", "", product.name));
      details.append(node("p", "product-description", product.description));
      const meta = node("div", "product-meta");
      meta.append(node("span", "product-price", currency.format(product.price)));
      const add = button(product.stock > 0 ? "Add to cart" : "Sold out", "button-dark", () =>
        guarded(async () => {
          if (!state.user) return showAuth("login");
          const currentQuantity = state.cart?.items.find(item => item.productId === product.id)?.quantity || 0;
          await request(`/api/cart/items/${product.id}`, {
            method: "PUT", body: JSON.stringify({ quantity: currentQuantity + 1 }),
          });
          await loadCart();
          notice(`${product.name} added to your cart.`);
        }));
      add.disabled = product.stock < 1;
      meta.append(add);
      details.append(meta, node("div", "stock-note", product.stock > 0 ? `${product.stock} available` : "Currently unavailable"));
      card.append(details);
      grid.append(card);
    }
  } catch (error) {
    grid.append(node("div", "empty-state", error.message));
  }
}

function pageHeading(eyebrow, title, detail) {
  const heading = node("div", "page-heading");
  const copy = node("div");
  copy.append(node("div", "eyebrow", eyebrow), node("h1", "page-title", title), node("p", "", detail));
  heading.append(copy);
  return heading;
}

async function renderCart() {
  await loadCart();
  app.append(pageHeading("Your selection", "Shopping cart", "Everything here is saved to your account."));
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
    quantity.setAttribute("aria-label", `Quantity for ${item.name}`);
    quantity.addEventListener("change", () => guarded(async () => {
      const next = Number.parseInt(quantity.value, 10);
      if (!Number.isInteger(next) || next < 1) throw new Error("Quantity must be at least one.");
      await request(`/api/cart/items/${item.productId}`, { method: "PUT", body: JSON.stringify({ quantity: next }) });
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
  subtotal.append(node("span", "", "Subtotal"), node("strong", "", currency.format(state.cart.total)));
  const delivery = node("div", "summary-line");
  delivery.append(node("span", "", "Delivery"), node("strong", "", "Free"));
  const total = node("div", "summary-line summary-total");
  total.append(node("span", "", "Total"), node("strong", "", currency.format(state.cart.total)));
  summary.append(subtotal, delivery, total);
  summary.append(field("Delivery address", "shipping-address", "textarea"));
  summary.append(button("Place COD order", "button-dark", () => guarded(async () => {
    const address = summary.querySelector("#shipping-address").value.trim();
    if (!address) throw new Error("Enter a delivery address to place your order.");
    const order = await request("/api/orders", {
      method: "POST", body: JSON.stringify({ shippingAddress: address }),
    });
    await loadCart();
    state.page = "orders";
    await render();
    notice(`Order #${order.id} confirmed. Pay cash on delivery.`);
  })));
  summary.append(node("p", "stock-note", "Payment is due in cash when your order arrives."));
  layout.append(items, summary);
  app.append(layout);
}

async function renderOrders() {
  const orders = await request("/api/orders");
  app.append(pageHeading("Your account", "Order history", "Track the latest status of your purchases."));
  if (!orders.length) {
    app.append(node("div", "empty-state", "No orders yet. Your next favourite is waiting in the shop."));
    return;
  }
  for (const order of orders) app.append(orderCard(order, false));
}

async function renderAccount() {
  const account = await request("/api/auth/me");
  app.append(pageHeading("Your details", "Account settings", "Update the name and password linked to your account."));
  const panel = node("section", "panel form-card");
  const form = node("form");
  form.append(field("Display name", "profile-name", "text", account.displayName));
  form.append(field("New password (leave blank to keep current)", "profile-password", "password", "", false));
  form.querySelector("#profile-password").minLength = 8;
  const error = node("p", "form-error");
  const submit = node("button", "button button-dark", "Save changes");
  submit.type = "submit";
  form.append(error, submit);
  form.addEventListener("submit", async event => {
    event.preventDefault();
    setBusy(form, true);
    error.textContent = "";
    const data = Object.fromEntries(new FormData(form));
    try {
      state.user = await request("/api/auth/me", { method: "PUT", body: JSON.stringify({
        displayName: data["profile-name"], newPassword: data["profile-password"] || null,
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

function orderCard(order, admin) {
  const card = node("article", "panel order-card");
  const top = node("div", "order-top");
  const title = node("div");
  title.append(node("h3", "", `Order #${order.id}`));
  const customer = admin ? ` · ${order.customerEmail}` : "";
  title.append(node("div", "order-meta", `${new Date(order.createdAt).toLocaleString()}${customer}`));
  top.append(title, node("span", "status-pill", order.status));
  card.append(top);
  card.append(node("div", "order-meta", `Ship to: ${order.shippingAddress}`));
  const lines = node("ul", "order-lines");
  for (const item of order.items) {
    const line = node("li");
    line.append(node("span", "", `${item.productName} × ${item.quantity}`));
    line.append(node("strong", "", currency.format(item.lineTotal)));
    lines.append(line);
  }
  card.append(lines);
  const total = node("div", "order-total");
  total.append(node("span", "", "Cash on delivery"), node("strong", "", currency.format(order.total)));
  card.append(total);
  return card;
}

async function renderAdmin() {
  app.replaceChildren();
  app.append(pageHeading("Store operations", "Manage your store", "Keep products, customers and orders in one place."));
  const tabs = node("div", "admin-tabs");
  for (const [key, label] of [["products", "Products"], ["users", "Customers"], ["orders", "Orders"]]) {
    const tab = node("button", `admin-tab ${state.adminTab === key ? "active" : ""}`, label);
    tab.type = "button";
    tab.addEventListener("click", () => {
      state.adminTab = key;
      guarded(renderAdmin);
    });
    tabs.append(tab);
  }
  app.append(tabs);
  const content = node("div");
  content.id = "admin-content";
  app.append(content);
  if (state.adminTab === "products") return renderAdminProducts();
  if (state.adminTab === "users") return renderAdminUsers();
  return renderAdminOrders();
}

async function renderAdminProducts() {
  const content = document.querySelector("#admin-content");
  content.replaceChildren();
  const products = await request("/api/admin/products");
  const layout = node("div", "admin-layout");
  const formCard = node("section", "panel form-card");
  const formHeading = node("h3", "", "Create a product");
  formCard.append(formHeading);
  const form = node("form");
  form.append(field("Product name", "product-name"));
  form.append(field("Description", "product-description", "textarea"));
  form.append(field("Price (INR)", "product-price", "number"));
  form.querySelector("#product-price").min = "0.01";
  form.querySelector("#product-price").step = "0.01";
  form.append(field("Stock quantity", "product-stock", "number"));
  form.querySelector("#product-stock").min = "0";
  const error = node("p", "form-error");
  const submit = node("button", "button button-dark", "Save product");
  submit.type = "submit";
  form.append(error, submit);
  let editingId = null;
  form.addEventListener("submit", async event => {
    event.preventDefault();
    setBusy(form, true);
    error.textContent = "";
    const data = Object.fromEntries(new FormData(form));
    try {
      await request(editingId ? `/api/admin/products/${editingId}` : "/api/admin/products", {
        method: editingId ? "PUT" : "POST",
        body: JSON.stringify({ name: data["product-name"], description: data["product-description"],
          price: Number(data["product-price"]), stock: Number(data["product-stock"]) }),
      });
      notice(editingId ? "Product updated." : "Product created.");
      await renderAdminProducts();
    } catch (cause) {
      error.textContent = cause.message;
      setBusy(form, false);
    }
  });
  formCard.append(form);
  const list = node("section", "panel admin-list");
  if (!products.length) list.append(node("div", "empty-state", "No products yet."));
  for (const product of products) {
    const row = node("div", "admin-row");
    const info = node("div", "admin-row-main");
    info.append(node("strong", "", product.name));
    info.append(node("span", "", `${currency.format(product.price)} · ${product.stock} in stock${product.active ? "" : " · archived"}`));
    const actions = node("div", "row-actions");
    if (product.active) actions.append(button("Edit", "button-outline", () => {
      editingId = product.id;
      formHeading.textContent = "Edit product";
      form.querySelector("#product-name").value = product.name;
      form.querySelector("#product-description").value = product.description;
      form.querySelector("#product-price").value = product.price;
      form.querySelector("#product-stock").value = product.stock;
      submit.textContent = "Update product";
      form.querySelector("#product-name").focus();
    }));
    if (product.active) actions.append(button("Archive", "button-danger", () => guarded(async () => {
      if (!window.confirm(`Archive "${product.name}"?`)) return;
      await request(`/api/admin/products/${product.id}`, { method: "DELETE" });
      await renderAdminProducts();
      notice("Product archived.");
    })));
    row.append(info, actions);
    list.append(row);
  }
  layout.append(formCard, list);
  content.append(layout);
}

async function renderAdminUsers() {
  const content = document.querySelector("#admin-content");
  content.replaceChildren();
  const users = await request("/api/admin/users");
  const layout = node("div", "admin-layout");
  const formCard = node("section", "panel form-card");
  formCard.append(node("h3", "", "Create an account"));
  const form = node("form");
  form.append(field("Email address", "user-email", "email"));
  form.append(field("Temporary password", "user-password", "password", "", false));
  form.querySelector("#user-password").minLength = 8;
  form.append(field("Display name", "user-name"));
  form.append(selectField("Role", "user-role", [["CUSTOMER", "Customer"], ["ADMIN", "Administrator"]], "CUSTOMER"));
  form.append(selectField("Account status", "user-enabled", [["true", "Enabled"], ["false", "Disabled"]], "true"));
  const error = node("p", "form-error");
  const submit = node("button", "button button-dark", "Create account");
  submit.type = "submit";
  form.append(error, submit);
  let editingUserId = null;
  const cancelEdit = button("Cancel editing", "button-outline hidden", () => {
    editingUserId = null;
    form.reset();
    form.querySelector("#user-email").disabled = false;
    form.querySelector("#user-password").required = false;
    form.querySelector("#user-role").disabled = false;
    form.querySelector("#user-enabled").disabled = false;
    formCard.querySelector("h3").textContent = "Create an account";
    submit.textContent = "Create account";
    cancelEdit.classList.add("hidden");
  });
  form.append(cancelEdit);
  form.addEventListener("submit", async event => {
    event.preventDefault();
    setBusy(form, true);
    const data = Object.fromEntries(new FormData(form));
    try {
      if (editingUserId) {
        await request(`/api/admin/users/${editingUserId}`, {
          method: "PUT",
          body: JSON.stringify({
            displayName: data["user-name"],
            role: form.querySelector("#user-role").value,
            enabled: form.querySelector("#user-enabled").value === "true",
          }),
        });
      } else {
        if (!data["user-password"]) throw new Error("Enter a temporary password.");
        await request("/api/admin/users", { method: "POST", body: JSON.stringify({
          email: data["user-email"], password: data["user-password"], displayName: data["user-name"],
          role: data["user-role"],
        }) });
      }
      await renderAdminUsers();
      notice(editingUserId ? "Account updated." : "Account created.");
    } catch (cause) {
      error.textContent = cause.message;
      setBusy(form, false);
    }
  });
  formCard.append(form);
  const list = node("section", "panel admin-list");
  for (const user of users) {
    const row = node("div", "admin-row");
    const info = node("div", "admin-row-main");
    info.append(node("strong", "", user.displayName));
    info.append(node("span", "", `${user.email} · ${user.role}${user.enabled ? "" : " · disabled"}`));
    const actions = node("div", "row-actions");
    actions.append(button("Edit", "button-outline", () => {
      editingUserId = user.id;
      formCard.querySelector("h3").textContent = "Edit account";
      form.querySelector("#user-email").value = user.email;
      form.querySelector("#user-email").disabled = true;
      form.querySelector("#user-password").value = "";
      form.querySelector("#user-password").required = false;
      form.querySelector("#user-name").value = user.displayName;
      form.querySelector("#user-role").value = user.role;
      form.querySelector("#user-enabled").value = String(user.enabled);
      form.querySelector("#user-role").disabled = user.id === state.user.id;
      form.querySelector("#user-enabled").disabled = user.id === state.user.id;
      submit.textContent = "Save account";
      cancelEdit.classList.remove("hidden");
      form.querySelector("#user-name").focus();
    }));
    if (user.id !== state.user.id && user.enabled) {
      actions.append(button("Disable", "button-danger", () => guarded(async () => {
        if (!window.confirm(`Disable account for ${user.email}?`)) return;
        await request(`/api/admin/users/${user.id}`, { method: "DELETE" });
        await renderAdminUsers();
      })));
    }
    row.append(info, actions);
    list.append(row);
  }
  layout.append(formCard, list);
  content.append(layout);
}

async function renderAdminOrders() {
  const content = document.querySelector("#admin-content");
  content.replaceChildren();
  const orders = await request("/api/admin/orders");
  if (!orders.length) {
    content.append(node("div", "empty-state", "No customer orders yet."));
    return;
  }
  const statuses = ["CONFIRMED", "PROCESSING", "SHIPPED", "DELIVERED"];
  for (const order of orders) {
    const card = orderCard(order, true);
    const controls = node("div", "row-actions");
    const select = node("select", "admin-select");
    select.setAttribute("aria-label", `Update order ${order.id} status`);
    for (const status of statuses) {
      const option = node("option", "", status);
      option.value = status;
      option.selected = status === order.status;
      select.append(option);
    }
    select.addEventListener("change", () => guarded(async () => {
      await request(`/api/admin/orders/${order.id}`, {
        method: "PATCH", body: JSON.stringify({ status: select.value }),
      });
      notice(`Order #${order.id} updated.`);
    }));
    controls.append(select);
    card.append(controls);
    content.append(card);
  }
}

async function start() {
  if (window.location.pathname === "/verify-email") {
    await renderVerifyPage();
    return;
  }
  await refreshUser();
  if (state.user) await loadCart();
  updateHeader();
  await render();
}

start().catch(error => {
  app.replaceChildren(node("div", "empty-state", error.message || "Unable to load the store."));
});
