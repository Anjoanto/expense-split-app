const output = document.getElementById("output");
const authInfo = document.getElementById("authInfo");
const groupsUl = document.getElementById("groups");

let token = localStorage.getItem("token") || "";
let user = localStorage.getItem("user") ? JSON.parse(localStorage.getItem("user")) : null;
renderAuth();

function renderAuth() {
  authInfo.textContent = user ? `Logged in as ${user.name} (#${user.id})` : "Not logged in";
}

function show(data) {
  output.textContent = typeof data === "string" ? data : JSON.stringify(data, null, 2);
}

async function api(path, options = {}) {
  const headers = { "Content-Type": "application/json", ...(options.headers || {}) };
  if (token) headers.Authorization = `Bearer ${token}`;
  const res = await fetch(path, { ...options, headers });
  const text = await res.text();
  let body = null;
  try {
    body = text ? JSON.parse(text) : {};
  } catch {
    body = text;
  }
  if (!res.ok) throw new Error(typeof body === "string" ? body : JSON.stringify(body));
  return body;
}

document.getElementById("registerBtn").onclick = async () => {
  try {
    const req = {
      name: document.getElementById("name").value,
      email: document.getElementById("email").value,
      password: document.getElementById("password").value,
    };
    const data = await api("/api/auth/register", { method: "POST", body: JSON.stringify(req) });
    show(data);
  } catch (e) {
    show(e.message);
  }
};

document.getElementById("loginBtn").onclick = async () => {
  try {
    const req = {
      email: document.getElementById("email").value,
      password: document.getElementById("password").value,
    };
    const data = await api("/api/auth/login", { method: "POST", body: JSON.stringify(req) });
    token = data.token;
    user = data.user;
    localStorage.setItem("token", token);
    localStorage.setItem("user", JSON.stringify(user));
    renderAuth();
    show(data);
  } catch (e) {
    show(e.message);
  }
};

document.getElementById("createGroupBtn").onclick = async () => {
  try {
    const req = { name: document.getElementById("groupName").value };
    const data = await api("/api/groups", { method: "POST", body: JSON.stringify(req) });
    show(data);
  } catch (e) {
    show(e.message);
  }
};

document.getElementById("loadGroupsBtn").onclick = async () => {
  try {
    const data = await api("/api/groups");
    groupsUl.innerHTML = "";
    data.forEach((g) => {
      const li = document.createElement("li");
      li.textContent = `#${g.id} ${g.name} (members: ${g.members}, expenses: ${g.expenses})`;
      groupsUl.appendChild(li);
    });
    show(data);
  } catch (e) {
    show(e.message);
  }
};

document.getElementById("addMemberBtn").onclick = async () => {
  try {
    const gid = document.getElementById("activeGroupId").value;
    const req = { email: document.getElementById("memberEmail").value };
    const data = await api(`/api/groups/${gid}/members`, { method: "POST", body: JSON.stringify(req) });
    show(data || "Member added");
  } catch (e) {
    show(e.message);
  }
};

document.getElementById("addExpenseBtn").onclick = async () => {
  try {
    const gid = document.getElementById("activeGroupId").value;
    const req = {
      title: document.getElementById("expenseTitle").value,
      amount: Number(document.getElementById("expenseAmount").value),
      paidBy: document.getElementById("paidBy").value ? Number(document.getElementById("paidBy").value) : null,
    };
    const data = await api(`/api/groups/${gid}/expenses`, { method: "POST", body: JSON.stringify(req) });
    show(data);
  } catch (e) {
    show(e.message);
  }
};

document.getElementById("loadExpensesBtn").onclick = async () => {
  try {
    const gid = document.getElementById("activeGroupId").value;
    const data = await api(`/api/groups/${gid}/expenses`);
    show(data);
  } catch (e) {
    show(e.message);
  }
};

document.getElementById("loadBalancesBtn").onclick = async () => {
  try {
    const gid = document.getElementById("activeGroupId").value;
    const data = await api(`/api/groups/${gid}/balances`);
    show(data);
  } catch (e) {
    show(e.message);
  }
};

document.getElementById("settleBtn").onclick = async () => {
  try {
    const gid = document.getElementById("activeGroupId").value;
    const req = {
      toUserId: Number(document.getElementById("settleToUser").value),
      amount: Number(document.getElementById("settleAmount").value),
    };
    const data = await api(`/api/groups/${gid}/settlements`, { method: "POST", body: JSON.stringify(req) });
    show(data);
  } catch (e) {
    show(e.message);
  }
};
