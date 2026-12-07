document.addEventListener("DOMContentLoaded", () => {
    const inputSenha = document.getElementById("campoSenha");
    const btnToggle = document.getElementById("btnMostrarOcultarSenha");

    if (inputSenha && btnToggle) {
        btnToggle.addEventListener("click", () => {
            const visivel = inputSenha.type === "text";
            inputSenha.type = visivel ? "password" : "text";
            btnToggle.textContent = visivel ? "Mostrar" : "Ocultar";
            btnToggle.setAttribute("aria-pressed", String(!visivel));
        });
    }
});
