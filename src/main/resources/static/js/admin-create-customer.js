"use strict";

document.addEventListener("DOMContentLoaded", () => {
    const form = document.getElementById("createCustomerForm");
    const alertBox = document.getElementById("formAlert");
    const submitButton = document.getElementById("submitButton");
    const resultCard = document.getElementById("createdCustomerCard");

    const csrfToken = document.querySelector('meta[name="_csrf"]')?.content;
    const csrfHeader = document.querySelector('meta[name="_csrf_header"]')?.content;

    function showAlert(message, type) {
        alertBox.textContent = message;
        alertBox.className = `bank-alert bank-alert-${type}`;
    }

    function setSubmitting(submitting) {
        submitButton.disabled = submitting;
        submitButton.innerHTML = submitting
            ? '<span class="spinner-border spinner-border-sm" aria-hidden="true"></span> Creating...'
            : '<i class="bi bi-person-plus"></i> Create Customer';
    }

    form.addEventListener("submit", async (event) => {
        event.preventDefault();

        if (!form.reportValidity()) {
            return;
        }

        if (!csrfToken || !csrfHeader) {
            showAlert("Security token unavailable. Refresh the page and try again.", "danger");
            return;
        }

        const initialBalance = Number(form.initialBalance.value);

        if (!Number.isFinite(initialBalance) || initialBalance < 0) {
            showAlert("Enter a valid non-negative opening balance.", "danger");
            return;
        }

        const requestBody = {
            fullName: form.fullName.value.trim(),
            email: form.email.value.trim(),
            phoneNumber: form.phoneNumber.value.trim(),
            accountType: form.accountType.value,
            initialBalance: form.initialBalance.value,
            password: form.password.value
        };

        setSubmitting(true);
        alertBox.className = "bank-alert d-none";
        resultCard.classList.add("d-none");

        try {
            const response = await fetch("/api/v1/admin/customers", {
                method: "POST",
                headers: {
                    "Content-Type": "application/json",
                    [csrfHeader]: csrfToken
                },
                body: JSON.stringify(requestBody)
            });

            const responseData = await response.json().catch(() => ({}));

            if (!response.ok) {
                throw new Error(
                    responseData.message ||
                    responseData.detail ||
                    responseData.error ||
                    "Customer creation failed."
                );
            }

            document.getElementById("createdAccountNumber").textContent =
                responseData.accountNumber;

            document.getElementById("createdFullName").textContent =
                responseData.fullName;

            document.getElementById("createdEmail").textContent =
                responseData.email;

            document.getElementById("createdBalance").textContent =
                new Intl.NumberFormat("en-IN", {
                    style: "currency",
                    currency: "INR"
                }).format(Number(responseData.balance));

            resultCard.classList.remove("d-none");

            form.reset();

            showAlert("Customer and bank account created successfully.", "success");

            resultCard.scrollIntoView({
                behavior: "smooth",
                block: "start"
            });

        } catch (error) {
            showAlert(error.message, "danger");
        } finally {
            setSubmitting(false);
        }
    });
});