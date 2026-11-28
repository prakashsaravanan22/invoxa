const adminApp = document.querySelector("#admin-app");
const loginPanel = document.querySelector("#admin-login");
const logoutButton = document.querySelector("#admin-logout");
const adminState = { user: null, tab: "products", config: null };
const money = new Intl.NumberFormat("en-IN", { style: "currency", currency: "INR" });

async function csrfToken() {
  const response = await fetch("/api/auth/csrf", { credentials: "same-origin" });
  if (!response.ok) throw new Error("Unable to start a secure request. Reload and try again.");
  return (await response.json()).token;
}

async function request(path, options = {}) {
  const method = options.method || "GET";
  const headers = { Accept: "application/json", ...(options.headers || {}) };
  if (options.body !== undefined) headers["Content-Type"] = "application/json";
  if (!["GET", "HEAD", "OPTIONS"].includes(method)) {
    headers["X-XSRF-TOKEN"] = await csrfToken();
  }
  const response = await fetch(path, { ...options, method, headers, credentials: "same-origin" });
  const contentType = response.headers.get("content-type") || "";
  const result = contentType.includes("json") ? await response.json() : null;
  if (!response.ok) throw new Error(result?.detail || result?.message || `Request failed (${response.status})`);
  return result;
}

async function upload(path, formData) {
  const response = await fetch(path, {
    method: "POST",
    headers: { "X-XSRF-TOKEN": await csrfToken(), Accept: "application/json" },
    body: formData,
    credentials: "same-origin",
  });
  const result = await response.json().catch(() => null);
  if (!response.ok) throw new Error(result?.detail || `Upload failed (${response.status})`);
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

function optionField(labelText, name, options, placeholder = "") {
  const wrapper = node("div", "field");
  const label = node("label", "", labelText);
  label.htmlFor = name;
  const input = node("input");
  input.id = name;
  input.name = name;
  input.type = "text";
  input.placeholder = placeholder;
  input.required = false;
  wrapper.append(label, input);
  if (options.length) {
    const list = node("datalist");
    list.id = `${name}-options`;
    for (const option of options) {
      const item = document.createElement("option");
      item.value = option;
      list.append(item);
    }
    input.setAttribute("list", list.id);
    wrapper.append(list);
  }
  return wrapper;
}

function configOptions(key) {
  const value = adminState.config?.[key];
  return Array.isArray(value) ? value.map(String).filter(Boolean) : [];
}

function notice(message) {
  const element = node("div", "notice", message);
  document.body.append(element);
  window.setTimeout(() => element.remove(), 3500);
}

async function guarded(action) {
  try {
    await action();
  } catch (error) {
    notice(error.message || "Something went wrong.");
  }
}

function showLogin() {
  adminApp.replaceChildren();
  loginPanel.replaceChildren();
  loginPanel.append(node("h2", "", "Administrator sign in"));
  loginPanel.append(node("p", "", "This page is not linked from the customer store."));
  const form = node("form");
  form.append(field("Phone number", "admin-phone", "tel"));
  form.append(field("Password", "admin-password", "password"));
  const error = node("p", "form-error");
  error.setAttribute("role", "alert");
  const submit = node("button", "button button-dark", "Sign in");
  submit.type = "submit";
  form.append(error, submit);
  form.addEventListener("submit", async event => {
    event.preventDefault();
    submit.disabled = true;
    error.textContent = "";
    try {
      adminState.user = await request("/api/admin/auth/login", {
        method: "POST",
        body: JSON.stringify({
          phone: form.querySelector("#admin-phone").value.trim(),
          password: form.querySelector("#admin-password").value,
        }),
      });
      loginPanel.classList.add("hidden");
      logoutButton.classList.remove("hidden");
      await renderAdmin();
    } catch (cause) {
      error.textContent = cause.message;
      submit.disabled = false;
    }
  });
  loginPanel.append(form);
  loginPanel.classList.remove("hidden");
}

logoutButton.addEventListener("click", () => guarded(async () => {
  await request("/api/auth/logout", { method: "POST" });
  adminState.user = null;
  logoutButton.classList.add("hidden");
  showLogin();
}));

async function renderAdmin() {
  adminApp.replaceChildren();
  adminApp.append(node("div", "eyebrow", "Store operations"));
  adminApp.append(node("h1", "page-title", "Manage your store"));
  const tabs = node("div", "admin-tabs");
  for (const [key, label] of [["products", "Products"], ["users", "Customers"], ["orders", "Orders"]]) {
    const tab = node("button", `admin-tab ${adminState.tab === key ? "active" : ""}`, label);
    tab.type = "button";
    tab.addEventListener("click", () => {
      adminState.tab = key;
      guarded(renderAdmin);
    });
    tabs.append(tab);
  }
  adminApp.append(tabs);
  const content = node("div", "admin-content");
  adminApp.append(content);
  if (adminState.tab === "products") return renderProducts(content);
  if (adminState.tab === "users") return renderUsers(content);
  return renderOrders(content);
}

async function renderProducts(content) {
  const products = await request("/api/admin/products");
  const layout = node("div", "admin-layout");
  const formCard = node("section", "panel form-card");
  let editingId = null;
  const heading = node("h3", "", "Create a product");
  formCard.append(heading);
  const form = node("form");
  form.append(field("Product name", "p-name"));
  form.append(field("Description", "p-description", "textarea"));
  form.append(field("SKU", "p-sku", "text", "", false));
  form.append(optionField("Category", "p-category", configOptions("categoryOptions"), "Select or type"));
  const price = field("Price (INR)", "p-price");
  price.querySelector("input").inputMode = "decimal";
  price.querySelector("input").placeholder = "0.00";
  form.append(price);
  form.append(optionField("GST % (blank = store default)", "p-gst", configOptions("gstOptions"), "Select or type"));
  const stock = field("Stock", "p-stock", "number");
  stock.querySelector("input").min = "0";
  form.append(stock);
  const imageField = field("Product image (PNG/JPG/WEBP, max 2 MB)", "p-image", "file", "", false);
  imageField.querySelector("input").required = true;
  form.append(imageField);
  const error = node("p", "form-error");
  const submit = node("button", "button button-dark", "Save product");
  submit.type = "submit";
  form.append(error, submit);
  form.addEventListener("submit", async event => {
    event.preventDefault();
    submit.disabled = true;
    error.textContent = "";
    const value = name => form.querySelector(`#${name}`).value.trim();
    const priceValue = Number(value("p-price"));
    const gstValue = value("p-gst").replace("%", "").trim();
    if (!Number.isFinite(priceValue) || priceValue < 0.01) throw new Error("Enter a valid price.");
    if (gstValue && !Number.isFinite(Number(gstValue))) throw new Error("Enter a valid GST percentage.");
    const payload = {
      name: value("p-name"), description: value("p-description"),
      sku: value("p-sku") || null, category: value("p-category") || null,
      price: priceValue, stock: Number(value("p-stock")),
      gstPercent: gstValue ? Number(gstValue) : null,
      imageUrl: null,
    };
    try {
      const file = form.querySelector("#p-image").files[0];
      if (!editingId && !file) throw new Error("Upload a product image before creating the product.");
      const saved = await request(editingId ? `/api/admin/products/${editingId}` : "/api/admin/products", {
        method: editingId ? "PUT" : "POST", body: JSON.stringify(payload),
      });
      if (file) {
        const data = new FormData();
        data.append("image", file);
        await upload(`/api/admin/products/${saved.id}/image`, data);
      }
      notice(editingId ? "Product updated." : "Product created.");
      await renderAdmin();
    } catch (cause) {
      error.textContent = cause.message;
      submit.disabled = false;
    }
  });
  formCard.append(form);

  const list = node("section", "panel admin-list");
  if (!products.length) list.append(node("div", "empty-state", "No products yet."));
  for (const product of products) {
    const row = node("div", "admin-row");
    const main = node("div", "admin-row-main");
    main.append(node("strong", "", product.name));
    main.append(node("span", "",
      `${money.format(product.price)} · GST ${product.gstPercent ?? "default"} · ${product.stock} in stock${product.active ? "" : " · archived"}`));
    const actions = node("div", "row-actions");
    if (product.active) {
      actions.append(button("Edit", "button-outline", () => {
        editingId = product.id;
        heading.textContent = "Edit product";
        form.querySelector("#p-name").value = product.name;
        form.querySelector("#p-description").value = product.description;
        form.querySelector("#p-sku").value = product.sku || "";
        form.querySelector("#p-category").value = product.category || "";
        form.querySelector("#p-price").value = product.price;
        form.querySelector("#p-gst").value = product.gstPercent ?? "";
        form.querySelector("#p-stock").value = product.stock;
        imageField.querySelector("input").required = false;
        submit.textContent = "Update product";
        form.scrollIntoView({ behavior: "smooth" });
      }));
      const fileInput = node("input");
      fileInput.type = "file";
      fileInput.accept = "image/png,image/jpeg,image/webp";
      fileInput.classList.add("hidden");
      fileInput.addEventListener("change", () => guarded(async () => {
        const file = fileInput.files[0];
        if (!file) return;
        const data = new FormData();
        data.append("image", file);
        await upload(`/api/admin/products/${product.id}/image`, data);
        notice("Image updated.");
        await renderAdmin();
      }));
      const changeImage = button("Change image", "button-outline", () => fileInput.click());
      actions.append(changeImage, fileInput);
      actions.append(button("Archive", "button-danger", () => guarded(async () => {
        if (!window.confirm(`Archive "${product.name}"?`)) return;
        await request(`/api/admin/products/${product.id}`, { method: "DELETE" });
        await renderAdmin();
      })));
    }
    row.append(main, actions);
    list.append(row);
  }
  layout.append(formCard, list);
  content.append(layout);
}

async function renderUsers(content) {
  const users = await request("/api/admin/users");
  const layout = node("div", "admin-layout");
  const formCard = node("section", "panel form-card");
  formCard.append(node("h3", "", "Create an account"));
  const form = node("form");
  form.append(field("Phone number", "u-phone", "tel"));
  form.append(field("Display name", "u-name"));
  form.append(selectField("Role", "u-role", [["CUSTOMER", "Customer"], ["ADMIN", "Administrator"]], "CUSTOMER"));
  form.append(field("Admin password (admins only, min 12 characters)", "u-password", "password", "", false));
  const error = node("p", "form-error");
  const submit = node("button", "button button-dark", "Create account");
  submit.type = "submit";
  form.append(error, submit);
  form.addEventListener("submit", async event => {
    event.preventDefault();
    submit.disabled = true;
    error.textContent = "";
    try {
      await request("/api/admin/users", { method: "POST", body: JSON.stringify({
        phone: form.querySelector("#u-phone").value.trim(),
        displayName: form.querySelector("#u-name").value.trim(),
        role: form.querySelector("#u-role").value,
        password: form.querySelector("#u-password").value || null,
      }) });
      notice("Account created.");
      await renderAdmin();
    } catch (cause) {
      error.textContent = cause.message;
      submit.disabled = false;
    }
  });
  formCard.append(form);
  const list = node("section", "panel admin-list");
  for (const user of users) {
    const row = node("div", "admin-row");
    const main = node("div", "admin-row-main");
    main.append(node("strong", "", user.displayName));
    main.append(node("span", "", `${user.phone} · ${user.role}${user.enabled ? "" : " · disabled"}`));
    const actions = node("div", "row-actions");
    const role = node("select", "admin-select");
    for (const value of ["CUSTOMER", "ADMIN"]) {
      const option = new Option(value, value);
      option.selected = value === user.role;
      role.append(option);
    }
    role.disabled = user.id === adminState.user.id;
    role.addEventListener("change", () => guarded(async () => {
      await request(`/api/admin/users/${user.id}`, { method: "PUT", body: JSON.stringify({
        displayName: user.displayName, role: role.value, enabled: user.enabled,
      }) });
      notice("Role updated.");
      await renderAdmin();
    }));
    actions.append(role);
    if (user.id !== adminState.user.id && user.enabled) {
      actions.append(button("Disable", "button-danger", () => guarded(async () => {
        if (!window.confirm(`Disable ${user.displayName}?`)) return;
        await request(`/api/admin/users/${user.id}`, { method: "DELETE" });
        await renderAdmin();
      })));
    }
    row.append(main, actions);
    list.append(row);
  }
  layout.append(formCard, list);
  content.append(layout);
}

async function renderOrders(content) {
  const orders = await request("/api/admin/orders");
  if (!orders.length) {
    content.append(node("div", "empty-state", "No customer orders yet."));
    return;
  }
  for (const order of orders) {
    const card = node("article", "panel order-card");
    const top = node("div", "order-top");
    const title = node("div");
    title.append(node("h3", "", `Order #${order.id}`));
    title.append(node("div", "order-meta",
      `${new Date(order.createdAt).toLocaleString()} · ${order.customerPhone}`));
    top.append(title, node("span", "status-pill", order.status.replaceAll("_", " ")));
    card.append(top);
    card.append(node("div", "order-meta", `Ship to: ${order.shippingAddress}`));
    const lines = node("ul", "order-lines");
    for (const item of order.items) {
      const line = node("li");
      line.append(node("span", "", `${item.productName} × ${item.quantity}`));
      line.append(node("strong", "", money.format(item.lineTotal)));
      lines.append(line);
    }
    card.append(lines);
    const total = node("div", "order-total");
    total.append(node("span", "", "Order total"), node("strong", "", money.format(order.total)));
    card.append(total);
    const actions = node("div", "row-actions");
    if (order.status === "AWAITING_INVOICE") {
      actions.append(button("Generate invoice", "button-dark", () => guarded(async () => {
        const invoice = await request(`/api/admin/orders/${order.id}/invoice`, { method: "POST" });
        notice(`Invoice ${invoice.invoiceNumber} generated.`);
        await renderAdmin();
      })));
    }
    if (order.status === "INVOICED") {
      actions.append(button("Mark payment received", "button-dark", () => guarded(async () => {
        await request(`/api/admin/orders/${order.id}/payment`, { method: "PATCH" });
        notice("Order marked as paid.");
        await renderAdmin();
      })));
    }
    if (order.invoiceNumber) {
      actions.append(button(`Download ${order.invoiceNumber}`, "button-outline", () =>
        window.open(`/api/orders/${order.id}/invoice`, "_blank")));
    }
    const statusSelect = node("select", "admin-select");
    for (const value of ["AWAITING_INVOICE", "INVOICED", "PAID", "CANCELLED"]) {
      const option = new Option(value.replaceAll("_", " "), value);
      option.selected = value === order.status;
      statusSelect.append(option);
    }
    statusSelect.addEventListener("change", () => guarded(async () => {
      await request(`/api/admin/orders/${order.id}`, {
        method: "PATCH", body: JSON.stringify({ status: statusSelect.value }),
      });
      notice("Status updated.");
      await renderAdmin();
    }));
    actions.append(statusSelect);
    card.append(actions);
    content.append(card);
  }
}

(async function init() {
  try {
    adminState.config = await request("/api/config");
  } catch {
    adminState.config = null;
  }
  try {
    adminState.user = await request("/api/auth/me");
  } catch {
    adminState.user = null;
  }
  if (adminState.user?.role === "ADMIN") {
    logoutButton.classList.remove("hidden");
    await renderAdmin();
  } else {
    showLogin();
  }
})();
