document.addEventListener("DOMContentLoaded", () => {
    const notifBtn = document.getElementById("btnNotificacoes");
    const notifMenu = document.getElementById("menuNotificacoes");
    const btnMarcarLidas = document.getElementById("btnMarcarNotificacoesLidas");

    if (notifBtn && notifMenu) {
        notifBtn.addEventListener("click", (ev) => {
            ev.stopPropagation();
            notifMenu.classList.toggle("open");
        });

        document.addEventListener("click", (ev) => {
            if (!notifMenu.contains(ev.target) && ev.target !== notifBtn) {
                notifMenu.classList.remove("open");
            }
        });
    }

    if (btnMarcarLidas) {
        btnMarcarLidas.addEventListener("click", async () => {
            const csrf = document.querySelector('meta[name="csrf-token"]')?.content || "";
            try {
                const resp = await fetch("/notificacoes/marcar-lidas", {
                    method: "POST",
                    headers: {
                        "X-CSRF-Token": csrf,
                        "Accept": "application/json"
                    }
                });
                if (resp.ok) {
                    const badge = document.getElementById("contadorNotificacoes");
                    if (badge) {
                        badge.remove();
                    }
                    document.querySelectorAll(".notif-item.unread").forEach(el => el.classList.remove("unread"));
                }
            } catch (_) {
                // Silencioso em caso de queda momentânea
            }
        });
    }
});
