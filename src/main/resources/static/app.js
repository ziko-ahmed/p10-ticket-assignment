// Live pages: a page whose <main> has data-live fetches itself every few seconds and swaps in what changed, so a
// supervisor sees new tickets, leave and alerts without reloading. It waits while someone is using a form, has a
// "Re-assign" or "Decline" box open, or is selecting text, and it keeps the message from the last form sent.
(() => {
    const EVERY_MS = 4000;
    const main = document.querySelector("main[data-live]");
    if (!main) {
        return;
    }

    const busy = () => {
        const active = document.activeElement;
        return document.body.classList.contains("dragging")
            || main.querySelector("details[open]")
            || (active && active !== document.body && active.matches("input, select, textarea"))
            || String(window.getSelection()).length > 0;
    };

    const refresh = async () => {
        if (document.hidden || busy()) {
            return;
        }
        try {
            const response = await fetch(location.href, {credentials: "same-origin", cache: "no-store"});
            if (!response.ok || response.redirected) {
                return; // signed out, or something went wrong: leave the page as it is
            }
            const fresh = new DOMParser().parseFromString(await response.text(), "text/html");
            const freshMain = fresh.querySelector("main[data-live]");
            if (!freshMain || busy()) {
                return;
            }
            const flash = main.querySelector(".flash");
            const keep = flash ? flash.innerHTML : "";
            const freshFlash = freshMain.querySelector(".flash");
            if (freshFlash) {
                freshFlash.innerHTML = keep;
            }
            if (freshMain.innerHTML !== main.innerHTML) {
                main.innerHTML = freshMain.innerHTML;
            }
            const menu = document.querySelector(".sidebar");
            const freshMenu = fresh.querySelector(".sidebar");
            if (menu && freshMenu && freshMenu.innerHTML !== menu.innerHTML) {
                menu.innerHTML = freshMenu.innerHTML;
            }
        } catch (ignored) {
            // the service is restarting: try again next time
        }
    };

    setInterval(refresh, EVERY_MS);
})();

// The agent's board: drag a card to another lane. Only lanes the ticket may move to light up and accept it;
// dropping posts the same form the "Move" menu does, so the page then shows the usual message.
(() => {
    let dragged = null;

    const lanes = () => document.querySelectorAll("[data-lane]");
    const clear = () => {
        document.body.classList.remove("dragging");
        lanes().forEach(lane => lane.classList.remove("drop-ok", "drop-no"));
        document.querySelectorAll(".kcard.is-dragging").forEach(card => card.classList.remove("is-dragging"));
        dragged = null;
    };

    document.addEventListener("dragstart", event => {
        const card = event.target.closest && event.target.closest(".kcard[data-ticket]");
        if (!card) {
            return;
        }
        dragged = card;
        const allowed = (card.dataset.moves || "").split(" ").filter(Boolean);
        const home = card.closest("[data-lane]");
        event.dataTransfer.effectAllowed = "move";
        event.dataTransfer.setData("text/plain", card.dataset.ticket);
        document.body.classList.add("dragging");
        card.classList.add("is-dragging");
        lanes().forEach(lane => {
            if (lane !== home) {
                lane.classList.add(allowed.includes(lane.dataset.lane) ? "drop-ok" : "drop-no");
            }
        });
    });

    document.addEventListener("dragover", event => {
        const lane = event.target.closest && event.target.closest("[data-lane].drop-ok");
        if (dragged && lane) {
            event.preventDefault();
            event.dataTransfer.dropEffect = "move";
        }
    });

    document.addEventListener("drop", event => {
        const lane = event.target.closest && event.target.closest("[data-lane].drop-ok");
        if (!dragged || !lane) {
            return;
        }
        event.preventDefault();
        const form = document.getElementById("move-form");
        form.action = form.action.replace(/\/me$/, "") + "/me/tickets/" + encodeURIComponent(dragged.dataset.ticket)
            + "/status";
        form.elements.status.value = lane.dataset.lane;
        clear();
        form.submit();
    });

    document.addEventListener("dragend", clear);
})();

// Filters that apply as soon as you pick something (the button stays for keyboards and no-JavaScript).
document.addEventListener("change", event => {
    const select = event.target;
    if (select.matches && select.matches("form[data-auto] select")) {
        select.form.submit();
    }
});
