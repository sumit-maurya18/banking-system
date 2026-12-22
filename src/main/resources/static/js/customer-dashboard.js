"use strict";

document.addEventListener("DOMContentLoaded", () => {
    const API = {
        accounts: "/api/v1/accounts",
        transactions: "/api/v1/transactions"
    };

    const elements = {
        refreshButton: document.getElementById("refreshDashboardButton"),
        dashboardMessage: document.getElementById("dashboardMessage"),
        totalAccounts: document.getElementById("totalAccounts"),
        totalBalance: document.getElementById("totalBalance"),
        activeAccounts: document.getElementById("activeAccounts"),
        accountsLoading: document.getElementById("accountsLoading"),
        accountsEmpty: document.getElementById("accountsEmpty"),
        accountsTableWrapper: document.getElementById("accountsTableWrapper"),
        accountsTableBody: document.getElementById("accountsTableBody"),

        historyAccount: document.getElementById("historyAccount"),
        loadHistoryButton: document.getElementById("loadHistoryButton"),
        historyMessage: document.getElementById("historyMessage"),
        historyLoading: document.getElementById("historyLoading"),
        historyEmpty: document.getElementById("historyEmpty"),
        historyTableWrapper: document.getElementById("historyTableWrapper"),
        historyTableBody: document.getElementById("historyTableBody"),

        transactionModal: document.getElementById("transactionModal"),
        transactionModalTitle: document.getElementById("transactionModalTitle"),
        transactionModalDescription: document.getElementById("transactionModalDescription"),
        closeTransactionModal: document.getElementById("closeTransactionModal"),
        cancelTransactionButton: document.getElementById("cancelTransactionButton"),
        transactionMessage: document.getElementById("transactionMessage"),
        transactionForm: document.getElementById("transactionForm"),
        transactionAccount: document.getElementById("transactionAccount"),
        destinationAccountGroup: document.getElementById("destinationAccountGroup"),
        destinationAccount: document.getElementById("destinationAccount"),
        transactionAmount: document.getElementById("transactionAmount"),
        submitTransactionButton: document.getElementById("submitTransactionButton")
    };

    let accounts = [];
    let currentOperation = null;

    const csrfToken = document.querySelector('meta[name="_csrf"]')?.content;
    const csrfHeader = document.querySelector('meta[name="_csrf_header"]')?.content;

    const currencyFormatter = new Intl.NumberFormat("en-IN", {
        style: "currency",
        currency: "INR",
        minimumFractionDigits: 2,
        maximumFractionDigits: 2
    });

    function showMessage(element, message, type = "danger") {
        if (!element) return;

        element.textContent = message;
        element.className = `bank-alert bank-alert-${type}`;
        element.hidden = false;
    }

    function clearMessage(element) {
        if (!element) return;

        element.textContent = "";
        element.hidden = true;
    }

    function formatCurrency(value) {
        const amount = Number(value);

        return Number.isFinite(amount)
            ? currencyFormatter.format(amount)
            : currencyFormatter.format(0);
    }

    function formatDate(value) {
        if (!value) return "-";

        const date = new Date(value);

        if (Number.isNaN(date.getTime())) {
            return String(value);
        }

        return date.toLocaleString("en-IN", {
            dateStyle: "medium",
            timeStyle: "short"
        });
    }

    function createCell(value) {
        const cell = document.createElement("td");
        cell.textContent = value ?? "-";
        return cell;
    }

    function getResponseMessage(data, fallback) {
        if (typeof data === "string" && data.trim()) {
            return data;
        }

        if (data && typeof data === "object") {
            return data.message
                || data.detail
                || data.error
                || data.title
                || fallback;
        }

        return fallback;
    }

    async function apiRequest(url, options = {}) {
        const headers = new Headers(options.headers || {});
        headers.set("Accept", "application/json");

        if (options.body) {
            headers.set("Content-Type", "application/json");
        }

        if (options.method && options.method.toUpperCase() !== "GET") {
            if (csrfToken && csrfHeader) {
                headers.set(csrfHeader, csrfToken);
            }
        }

        const response = await fetch(url, {
            ...options,
            headers,
            credentials: "same-origin"
        });

        const responseText = await response.text();
        let data = null;

        if (responseText) {
            try {
                data = JSON.parse(responseText);
            } catch {
                data = responseText;
            }
        }

        if (!response.ok) {
            throw new Error(
                getResponseMessage(
                    data,
                    `Request failed with HTTP ${response.status}.`
                )
            );
        }

        return data;
    }

    function populateAccountSelect(select, includePlaceholder = true) {
        if (!select) return;

        select.replaceChildren();

        if (includePlaceholder) {
            const placeholder = document.createElement("option");
            placeholder.value = "";
            placeholder.textContent = "Select account";
            select.appendChild(placeholder);
        }

        accounts.forEach(account => {
            const option = document.createElement("option");
            option.value = account.accountId;
            option.textContent =
                `${account.accountNumber} (${account.accountType})`;
            select.appendChild(option);
        });
    }

    function renderAccounts() {
        const selectedHistoryAccount = elements.historyAccount.value;

        elements.accountsTableBody.replaceChildren();

        const activeCount = accounts.filter(
            account => account.status === "ACTIVE"
        ).length;

        const totalBalance = accounts.reduce(
            (total, account) => total + Number(account.balance || 0),
            0
        );

        elements.totalAccounts.textContent = accounts.length;
        elements.totalBalance.textContent = formatCurrency(totalBalance);
        elements.activeAccounts.textContent = activeCount;

        elements.accountsLoading.hidden = true;
        elements.accountsEmpty.hidden = accounts.length !== 0;
        elements.accountsTableWrapper.hidden = accounts.length === 0;

        accounts.forEach(account => {
            const row = document.createElement("tr");

            row.appendChild(createCell(account.accountNumber));
            row.appendChild(createCell(account.accountType));
            row.appendChild(createCell(formatCurrency(account.balance)));

            const statusCell = document.createElement("td");
            const status = document.createElement("span");

            status.textContent = account.status || "UNKNOWN";
            status.className = `bank-status-${String(
                account.status || "unknown"
            ).toLowerCase()}`;

            statusCell.appendChild(status);
            row.appendChild(statusCell);

            const actionCell = document.createElement("td");
            const historyButton = document.createElement("button");

            historyButton.type = "button";
            historyButton.className = "bank-btn bank-btn-secondary";
            historyButton.textContent = "History";

            historyButton.addEventListener("click", () => {
                elements.historyAccount.value = String(account.accountId);
                loadTransactionHistory();
            });

            actionCell.appendChild(historyButton);
            row.appendChild(actionCell);

            elements.accountsTableBody.appendChild(row);
        });

        populateAccountSelect(elements.historyAccount);
        populateAccountSelect(elements.transactionAccount);

        if (accounts.some(
            account => String(account.accountId) === selectedHistoryAccount
        )) {
            elements.historyAccount.value = selectedHistoryAccount;
        }
    }

    async function loadAccounts() {
        elements.accountsLoading.hidden = false;
        elements.accountsEmpty.hidden = true;
        elements.accountsTableWrapper.hidden = true;

        clearMessage(elements.dashboardMessage);

        try {
            const data = await apiRequest(API.accounts);
            accounts = Array.isArray(data) ? data : [];

            renderAccounts();
        } catch (error) {
            elements.accountsLoading.hidden = true;

            showMessage(
                elements.dashboardMessage,
                error.message || "Unable to load accounts."
            );
        }
    }

    async function loadTransactionHistory() {
        const accountId = elements.historyAccount.value;

        clearMessage(elements.historyMessage);
        elements.historyTableBody.replaceChildren();

        elements.historyEmpty.hidden = true;
        elements.historyTableWrapper.hidden = true;

        if (!accountId) {
            showMessage(
                elements.historyMessage,
                "Select an account before loading transaction history.",
                "warning"
            );
            return;
        }

        elements.historyLoading.hidden = false;
        elements.loadHistoryButton.disabled = true;

        try {
            const data = await apiRequest(
                `${API.accounts}/${encodeURIComponent(accountId)}/transactions`
            );

            const transactions = Array.isArray(data) ? data : [];

            elements.historyTableBody.replaceChildren();
            elements.historyLoading.hidden = true;
            elements.historyEmpty.hidden = transactions.length !== 0;
            elements.historyTableWrapper.hidden = transactions.length === 0;

            transactions.forEach(transaction => {
                const row = document.createElement("tr");

                row.appendChild(createCell(transaction.transactionId));
                row.appendChild(createCell(transaction.transactionType));
                row.appendChild(createCell(formatCurrency(transaction.amount)));
                row.appendChild(createCell(transaction.status));
                row.appendChild(createCell(formatDate(transaction.createdAt)));
                row.appendChild(createCell(formatDate(transaction.completedAt)));

                elements.historyTableBody.appendChild(row);
            });
        } catch (error) {
            elements.historyLoading.hidden = true;

            showMessage(
                elements.historyMessage,
                error.message || "Unable to load transaction history."
            );
        } finally {
            elements.loadHistoryButton.disabled = false;
        }
    }

    function openTransactionModal(operation) {
        currentOperation = operation;

        clearMessage(elements.transactionMessage);
        elements.transactionForm.reset();

        const operationDetails = {
            deposit: {
                title: "Deposit Money",
                description: "Add money to your selected account.",
                endpoint: `${API.transactions}/deposit`
            },
            withdraw: {
                title: "Withdraw Money",
                description: "Withdraw money from your selected account.",
                endpoint: `${API.transactions}/withdraw`
            },
            transfer: {
                title: "Transfer Money",
                description: "Transfer money to another bank account using its account number.",
                endpoint: `${API.transactions}/transfer`
            }
        };

        const details = operationDetails[operation];

        if (!details) return;

        elements.transactionModalTitle.textContent = details.title;
        elements.transactionModalDescription.textContent = details.description;

        const isTransfer = operation === "transfer";

        elements.destinationAccountGroup.hidden = !isTransfer;
        elements.destinationAccount.required = isTransfer;
        elements.destinationAccount.value = "";

        populateAccountSelect(elements.transactionAccount);

        elements.transactionModal.hidden = false;
        elements.transactionModal.setAttribute("aria-hidden", "false");
        elements.transactionAccount.focus();
    }

    function closeTransactionModal() {
        if (!elements.transactionModal) return;

        elements.transactionModal.hidden = true;
        elements.transactionModal.setAttribute("aria-hidden", "true");

        elements.transactionForm.reset();
        clearMessage(elements.transactionMessage);

        currentOperation = null;
    }

    async function submitTransaction(event) {
        event.preventDefault();

        if (!currentOperation) return;

        clearMessage(elements.transactionMessage);

        const accountId = Number(elements.transactionAccount.value);
        const amountValue = elements.transactionAmount.value.trim();
        const amount = Number(amountValue);

        if (!Number.isInteger(accountId) || accountId <= 0) {
            showMessage(
                elements.transactionMessage,
                "Select a valid source account."
            );
            return;
        }

        const sourceAccount = accounts.find(
            account => String(account.accountId) === String(accountId)
        );

        if (!sourceAccount || sourceAccount.status !== "ACTIVE") {
            showMessage(
                elements.transactionMessage,
                "Select an active source account."
            );
            return;
        }

        if (
            !/^\d+(\.\d{1,2})?$/.test(amountValue)
            || !Number.isFinite(amount)
            || amount <= 0
        ) {
            showMessage(
                elements.transactionMessage,
                "Enter an amount greater than zero with no more than two decimal places."
            );
            return;
        }

        let requestBody;
        let endpoint;

        if (currentOperation === "deposit") {
            endpoint = `${API.transactions}/deposit`;

            requestBody = {
                accountId,
                amount: amountValue
            };
        } else if (currentOperation === "withdraw") {
            endpoint = `${API.transactions}/withdraw`;

            requestBody = {
                accountId,
                amount: amountValue
            };
        } else if (currentOperation === "transfer") {
            const destinationAccountNumber =
                elements.destinationAccount.value.trim();

            if (!destinationAccountNumber) {
                showMessage(
                    elements.transactionMessage,
                    "Enter a destination account number."
                );
                return;
            }

            if (destinationAccountNumber.length > 20) {
                showMessage(
                    elements.transactionMessage,
                    "Destination account number cannot exceed 20 characters."
                );
                return;
            }

            if (sourceAccount.accountNumber === destinationAccountNumber) {
                showMessage(
                    elements.transactionMessage,
                    "Source and destination accounts must be different."
                );
                return;
            }

            endpoint = `${API.transactions}/transfer`;

            requestBody = {
                sourceAccountId: accountId,
                destinationAccountNumber,
                amount: amountValue
            };
        } else {
            showMessage(
                elements.transactionMessage,
                "Unsupported transaction operation."
            );
            return;
        }

        elements.submitTransactionButton.disabled = true;
        elements.submitTransactionButton.textContent = "Processing...";

        try {
            const result = await apiRequest(endpoint, {
                method: "POST",
                headers: {
                    "Idempotency-Key": crypto.randomUUID()
                },
                body: JSON.stringify(requestBody)
            });

            const transactionId = result?.transactionId;
            const status = result?.status || "UNKNOWN";

            const transactionReference = transactionId
                ? `Transaction #${transactionId}`
                : "Transaction";

            if (status === "COMPLETED") {
                showMessage(
                    elements.transactionMessage,
                    `${transactionReference} completed successfully.`,
                    "success"
                );
            } else if (status === "REJECTED" || status === "FAILED") {
                showMessage(
                    elements.transactionMessage,
                    `${transactionReference} was not successful. Status: ${status}.`,
                    "danger"
                );
            } else {
                showMessage(
                    elements.transactionMessage,
                    `${transactionReference} was accepted for processing. Current status: ${status}.`,
                    "warning"
                );
            }

            await loadAccounts();

            if (elements.historyAccount.value) {
                await loadTransactionHistory();
            }

            elements.transactionForm.reset();
        } catch (error) {
            showMessage(
                elements.transactionMessage,
                error.message || "Transaction could not be submitted."
            );
        } finally {
            elements.submitTransactionButton.disabled = false;
            elements.submitTransactionButton.textContent = "Submit Transaction";
        }
    }

    document.querySelectorAll("[data-operation]").forEach(button => {
        button.addEventListener("click", () => {
            openTransactionModal(button.dataset.operation);
        });
    });

    elements.refreshButton?.addEventListener("click", loadAccounts);

    elements.loadHistoryButton?.addEventListener(
        "click",
        loadTransactionHistory
    );

    elements.transactionForm?.addEventListener(
        "submit",
        submitTransaction
    );

    elements.closeTransactionModal?.addEventListener(
        "click",
        closeTransactionModal
    );

    elements.cancelTransactionButton?.addEventListener(
        "click",
        closeTransactionModal
    );

    document.addEventListener("keydown", event => {
        if (
            event.key === "Escape"
            && elements.transactionModal
            && !elements.transactionModal.hidden
        ) {
            closeTransactionModal();
        }
    });

    loadAccounts();
});