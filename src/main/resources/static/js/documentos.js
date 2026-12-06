document.addEventListener("DOMContentLoaded", () => {
    const dropzone = document.getElementById("dropzonePdf");
    const inputArquivos = document.getElementById("inputArquivosPdf");
    const listaSelecionados = document.getElementById("listaArquivosSelecionados");
    const selectProcesso = document.getElementById("selectProcessoCliente");
    const inputSolicitacao = document.getElementById("inputIdSolicitacao");
    const bannerSolicitacao = document.getElementById("bannerSolicitacaoAtiva");
    const textoSolicitacao = document.getElementById("textoSolicitacaoAtiva");
    const btnLimparSolicitacao = document.getElementById("btnCancelarVinculoSolicitacao");

    const atualizarResumoArquivos = () => {
        if (!inputArquivos || !listaSelecionados) return;
        const files = Array.from(inputArquivos.files || []);
        if (files.length === 0) {
            listaSelecionados.textContent = "Nenhum arquivo selecionado.";
            return;
        }
        listaSelecionados.innerHTML = files.map(f => {
            const kb = (f.size / 1024).toFixed(1);
            return `<div>• <strong>${f.name}</strong> (${kb} KB)</div>`;
        }).join("");
    };

    if (dropzone && inputArquivos) {
        dropzone.addEventListener("click", () => inputArquivos.click());
        inputArquivos.addEventListener("change", atualizarResumoArquivos);

        dropzone.addEventListener("dragover", (ev) => {
            ev.preventDefault();
            dropzone.classList.add("dragover");
        });
        dropzone.addEventListener("dragleave", () => {
            dropzone.classList.remove("dragover");
        });
        dropzone.addEventListener("drop", (ev) => {
            ev.preventDefault();
            dropzone.classList.remove("dragover");
            if (ev.dataTransfer.files && ev.dataTransfer.files.length > 0) {
                inputArquivos.files = ev.dataTransfer.files;
                atualizarResumoArquivos();
            }
        });
    }

    document.querySelectorAll(".btn-atender-solicitacao").forEach((btn) => {
        btn.addEventListener("click", () => {
            const procId = btn.dataset.processoId;
            const solId = btn.dataset.solicitacaoId;
            const titulo = btn.dataset.titulo;
            if (selectProcesso && procId) {
                selectProcesso.value = procId;
            }
            if (inputSolicitacao && solId) {
                inputSolicitacao.value = solId;
            }
            if (bannerSolicitacao && textoSolicitacao) {
                textoSolicitacao.textContent = `Respondendo à solicitação: "${titulo}"`;
                bannerSolicitacao.style.display = "flex";
            }
            selectProcesso?.focus();
        });
    });

    btnLimparSolicitacao?.addEventListener("click", () => {
        if (inputSolicitacao) inputSolicitacao.value = "";
        if (bannerSolicitacao) bannerSolicitacao.style.display = "none";
    });
});
