// script.js — shared helper and page logic for IXIX Bank
const API_BASE = "http://localhost:8000/api";

function authHeaders() {
    const token = localStorage.getItem("token");
    return token ? { "Authorization": "Bearer " + token } : {};
}

async function postForm(url, formData) {
    const headers = { "Content-Type": "application/x-www-form-urlencoded", ...authHeaders() };
    const body = new URLSearchParams(formData).toString();
    const res = await fetch(url, { method: "POST", headers, body });
    return await res.json();
}

async function getJson(url) {
    const headers = { ...authHeaders() };
    const res = await fetch(url, { headers });
    return await res.json();
}

// Customers
async function loadCustomers() {
    try {
        const data = await getJson(API_BASE + "/customers");
        const tbody = document.querySelector('#customersTable tbody') || document.querySelector('#customersTable');
        if (!tbody) return;
        // normalize target to tbody
        if (tbody.tagName === 'TABLE') tbody.innerHTML = `<tr><th>ID</th><th>Name</th><th>Contact</th><th>Address</th></tr>`;
        else tbody.innerHTML = '';
        const container = (document.querySelector('#customersTable tbody') || document.querySelector('#customersTable'));
        if (Array.isArray(data)) {
            const parent = container.tagName==='TBODY' ? container : container;
            parent.innerHTML = '';
            for (let c of data) {
                const tr = document.createElement('tr');
                tr.innerHTML = `<td>${c.id}</td><td>${c.name}</td><td>${c.contact||''}</td><td>${c.address||''}</td>`;
                parent.appendChild(tr);
            }
        }
    } catch (err) { console.error(err); }
}

async function addCustomer(e) {
    e.preventDefault();
    const formData = new FormData(e.target);
    const j = await postForm(API_BASE + "/customers", formData);
    if (j.status === "ok") { alert("Customer added"); loadCustomers(); e.target.reset(); } else alert("Error: " + (j.message||'Failed'));
}

// Accounts
async function loadAccounts() {
    try {
        const data = await getJson(API_BASE + "/accounts");
        const tbody = document.querySelector('#accountsTable tbody') || document.querySelector('#accountsTable');
        if (!tbody) return;
        tbody.innerHTML = '';
        for (const a of data) {
            const tr = document.createElement('tr');
            tr.innerHTML = `<td>${a.id}</td><td>${a.customerId}</td><td>${a.type||''}</td><td>${Number(a.balance).toFixed(2)}</td>`;
            tbody.appendChild(tr);
        }
    } catch (err) { console.error(err); }
}

async function addAccount(e) {
    e.preventDefault();
    const fd = new FormData(e.target);
    const j = await postForm(API_BASE + "/accounts", fd);
    if (j.status === "ok") { alert("Account created"); loadAccounts(); e.target.reset(); } else alert("Error");
}

// Beneficiaries
async function loadBeneficiaries() {
    try {
        const data = await getJson(API_BASE + "/beneficiaries");
        const tbody = document.querySelector('#benefTable tbody') || document.querySelector('#beneficiariesTable tbody');
        if (!tbody) return;
        tbody.innerHTML = '';
        for (const b of data) {
            const tr = document.createElement('tr');
            tr.innerHTML = `<td>${b.id}</td><td>${b.customerId}</td><td>${b.name}</td><td>${b.accountNumber}</td><td>${b.bankDetails||''}</td>`;
            tbody.appendChild(tr);
        }
    } catch (err) { console.error(err); }
}

async function addBeneficiary(e) {
    e.preventDefault();
    const fd = new FormData(e.target);
    const j = await postForm(API_BASE + "/beneficiaries", fd);
    if (j.status === "ok") { alert("Beneficiary added"); loadBeneficiaries(); e.target.reset(); } else alert("Error");
}

// Transfers
async function transferAmount(e) {
    e.preventDefault();
    const fd = new FormData(e.target);
    const j = await postForm(API_BASE + "/transactions/transfer", fd);
    if (j.status === "ok") { alert("Transfer success"); e.target.reset(); } else alert("Transfer failed: " + (j.message||''));
}

// Init: attach forms and loaders
document.addEventListener("DOMContentLoaded", () => {
    if (document.getElementById("customersTable")) loadCustomers();
    if (document.getElementById("accountsTable")) loadAccounts();
    if (document.getElementById("benefTable") || document.getElementById("beneficiariesTable")) loadBeneficiaries();

    const custForm = document.getElementById("addCustomerForm"); if (custForm) custForm.addEventListener("submit", addCustomer);
    const accForm = document.getElementById("addAccountForm"); if (accForm) accForm.addEventListener("submit", addAccount);
    const benForm = document.getElementById("addBenefForm") || document.getElementById("addBeneficiaryForm"); if (benForm) benForm.addEventListener("submit", addBeneficiary);

    const txForm = document.getElementById("transferForm"); if (txForm) txForm.addEventListener("submit", transferAmount);
});
