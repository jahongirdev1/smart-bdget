// Turns each <input type="date"> into a themed calendar popover; the input keeps its name and ISO value, so forms
// submit unchanged. Browsers without the Popover API keep the native picker.
(() => {
    if (!Object.hasOwn(HTMLElement.prototype, "popover")) {
        return;
    }
    const labels = window.uiLabels;
    const lang = document.documentElement.lang || "kk";
    const shortDate = new Intl.DateTimeFormat(lang, {day: "2-digit", month: "2-digit", year: "numeric"});
    const longDate = new Intl.DateTimeFormat(lang, {day: "numeric", month: "long", year: "numeric"});
    const monthTitle = new Intl.DateTimeFormat(lang, {month: "long", year: "numeric"});
    const weekdayName = new Intl.DateTimeFormat(lang, {weekday: "short"});
    // 1 January 2024 was a Monday; weeks in Kazakhstan start on Monday.
    const weekdays = Array.from({length: 7}, (_, index) => weekdayName.format(new Date(2024, 0, 1 + index)));
    let nextId = 0;

    const toIso = (date) => [date.getFullYear(), String(date.getMonth() + 1).padStart(2, "0"),
        String(date.getDate()).padStart(2, "0")].join("-");
    const fromIso = (text) => {
        const match = /^(\d{4})-(\d{2})-(\d{2})$/.exec(text || "");
        return match ? new Date(Number(match[1]), Number(match[2]) - 1, Number(match[3])) : null;
    };
    const sameDay = (first, second) => first && second && toIso(first) === toIso(second);
    const addDays = (date, days) => new Date(date.getFullYear(), date.getMonth(), date.getDate() + days);
    const addMonths = (date, months) => {
        const target = new Date(date.getFullYear(), date.getMonth() + months, 1);
        const lastDay = new Date(target.getFullYear(), target.getMonth() + 1, 0).getDate();
        return new Date(target.getFullYear(), target.getMonth(), Math.min(date.getDate(), lastDay));
    };

    function element(tag, className, text) {
        const node = document.createElement(tag);
        if (className) {
            node.className = className;
        }
        if (text !== undefined) {
            node.textContent = text;
        }
        return node;
    }

    function upgrade(input) {
        const trigger = element("button", "date-trigger");
        trigger.type = "button";
        trigger.setAttribute("aria-haspopup", "dialog");
        const panel = element("div", "datepicker");
        panel.id = "datepicker-" + nextId++;
        panel.popover = "auto";
        panel.setAttribute("role", "dialog");
        panel.setAttribute("aria-label", labels.chooseDate);
        trigger.setAttribute("aria-controls", panel.id);

        const header = element("div", "datepicker-header");
        const previous = element("button", "datepicker-step", "‹");
        const next = element("button", "datepicker-step", "›");
        const title = element("p", "datepicker-title");
        previous.type = next.type = "button";
        previous.setAttribute("aria-label", labels.previousMonth);
        next.setAttribute("aria-label", labels.nextMonth);
        title.setAttribute("aria-live", "polite");
        header.append(previous, title, next);

        const grid = element("div", "datepicker-grid");
        const footer = element("div", "datepicker-footer");
        const clear = element("button", "datepicker-action", labels.clear);
        const today = element("button", "datepicker-action", labels.today);
        clear.type = today.type = "button";
        footer.append(clear, today);
        panel.append(header, grid, footer);
        document.body.append(panel);

        input.type = "hidden";
        input.after(trigger);
        let focused = fromIso(input.value) || new Date();

        function showValue() {
            const value = fromIso(input.value);
            trigger.textContent = value ? shortDate.format(value) : labels.placeholder;
            trigger.classList.toggle("is-empty", !value);
        }

        function render(focusDay) {
            title.textContent = monthTitle.format(focused);
            grid.replaceChildren(...weekdays.map((name) => {
                const cell = element("span", "datepicker-weekday", name);
                cell.setAttribute("aria-hidden", "true");
                return cell;
            }));
            const firstOfMonth = new Date(focused.getFullYear(), focused.getMonth(), 1);
            const start = addDays(firstOfMonth, -((firstOfMonth.getDay() + 6) % 7));
            const selected = fromIso(input.value);
            for (let index = 0; index < 42; index++) {
                const day = addDays(start, index);
                const button = element("button", "datepicker-day", String(day.getDate()));
                button.type = "button";
                button.dataset.date = toIso(day);
                button.setAttribute("aria-label", longDate.format(day));
                button.tabIndex = sameDay(day, focused) ? 0 : -1;
                button.classList.toggle("is-outside", day.getMonth() !== focused.getMonth());
                button.classList.toggle("is-today", sameDay(day, new Date()));
                if (sameDay(day, selected)) {
                    button.setAttribute("aria-pressed", "true");
                }
                grid.append(button);
            }
            if (focusDay) {
                grid.querySelector('[tabindex="0"]').focus();
            }
        }

        function choose(date) {
            input.value = date ? toIso(date) : "";
            input.dispatchEvent(new Event("change", {bubbles: true}));
            showValue();
            panel.hidePopover();
            trigger.focus();
        }

        function moveFocus(date) {
            focused = date;
            render(true);
        }

        // Opens below the field, or above it when the viewport has no room below.
        function place() {
            const field = trigger.getBoundingClientRect();
            const height = panel.offsetHeight;
            const below = field.bottom + 6;
            panel.style.top = (below + height > innerHeight && field.top - height - 6 > 0
                ? field.top - height - 6 : below) + "px";
            panel.style.left = Math.max(8, Math.min(field.left, innerWidth - panel.offsetWidth - 8)) + "px";
        }

        trigger.addEventListener("click", () => {
            focused = fromIso(input.value) || new Date();
            render(false);
            panel.togglePopover();
        });
        panel.addEventListener("toggle", (event) => {
            trigger.setAttribute("aria-expanded", String(event.newState === "open"));
            if (event.newState === "open") {
                place();
                grid.querySelector('[tabindex="0"]').focus();
            }
        });
        previous.addEventListener("click", () => {
            focused = addMonths(focused, -1);
            render(false);
        });
        next.addEventListener("click", () => {
            focused = addMonths(focused, 1);
            render(false);
        });
        clear.addEventListener("click", () => choose(null));
        today.addEventListener("click", () => choose(new Date()));
        grid.addEventListener("click", (event) => {
            const day = event.target.closest(".datepicker-day");
            if (day) {
                choose(fromIso(day.dataset.date));
            }
        });
        grid.addEventListener("keydown", (event) => {
            const steps = {ArrowLeft: -1, ArrowRight: 1, ArrowUp: -7, ArrowDown: 7};
            if (event.key in steps) {
                moveFocus(addDays(focused, steps[event.key]));
            } else if (event.key === "PageUp" || event.key === "PageDown") {
                moveFocus(addMonths(focused, event.key === "PageUp" ? -1 : 1));
            } else if (event.key === "Home" || event.key === "End") {
                const weekday = (focused.getDay() + 6) % 7;
                moveFocus(addDays(focused, event.key === "Home" ? -weekday : 6 - weekday));
            } else {
                return;
            }
            event.preventDefault();
        });
        addEventListener("resize", () => panel.matches(":popover-open") && place());
        showValue();
    }

    document.querySelectorAll('input[type="date"]').forEach(upgrade);
})();
