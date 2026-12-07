document.addEventListener("DOMContentLoaded", () => {
    const csrfToken = document.querySelector('meta[name="csrf-token"]')?.content || "";
    const podeCriarEditar = document.body.dataset.podeGerenciarTarefas === "true";
    const mapaEquipeEl = document.getElementById("dadosMembrosPorProcesso");
    const membrosPorProcesso = mapaEquipeEl ? JSON.parse(mapaEquipeEl.textContent || "{}") : {};

    const modal = document.getElementById("modalTarefa");
    const formTarefa = document.getElementById("formTarefa");
    const modalTitulo = document.getElementById("tituloModalTarefa");
    const alertaErroModal = document.getElementById("erroModalTarefa");
    const alertaFeedbackQuadro = document.getElementById("feedbackQuadroTarefas");

    const campoIdTarefa = document.getElementById("tarefaId");
    const campoTitulo = document.getElementById("tarefaTitulo");
    const campoDescricao = document.getElementById("tarefaDescricao");
    const campoProcesso = document.getElementById("tarefaProcesso");
    const campoResponsavel = document.getElementById("tarefaResponsavel");
    const campoDataLimite = document.getElementById("tarefaDataLimite");

    const escaparHtml = (texto) => {
        const div = document.createElement("div");
        div.textContent = texto ?? "";
        return div.innerHTML;
    };

    const exibirFeedback = (mensagem, erro = false) => {
        if (!alertaFeedbackQuadro) return;
        alertaFeedbackQuadro.className = erro ? "alert alert-danger" : "alert alert-success";
        alertaFeedbackQuadro.textContent = mensagem;
        alertaFeedbackQuadro.style.display = "flex";
        setTimeout(() => {
            alertaFeedbackQuadro.style.display = "none";
        }, 4500);
    };

    const atualizarContadoresColunas = () => {
        ["ATRIBUIDA", "EM_ANDAMENTO", "CONCLUIDA"].forEach((status) => {
            const lista = document.querySelector(`.kanban-cards[data-coluna-status="${status}"]`);
            const contador = document.getElementById(`contador-${status}`);
            if (lista && contador) {
                contador.textContent = String(lista.querySelectorAll(".task-card").length);
            }
        });
        const pendentes = document.querySelectorAll(
            '.kanban-cards[data-coluna-status="ATRIBUIDA"] .task-card, .kanban-cards[data-coluna-status="EM_ANDAMENTO"] .task-card'
        ).length;
        const concluidas = document.querySelectorAll(
            '.kanban-cards[data-coluna-status="CONCLUIDA"] .task-card'
        ).length;
        const kpiPend = document.getElementById("kpiPendentes");
        const kpiConc = document.getElementById("kpiConcluidas");
        if (kpiPend) kpiPend.textContent = String(pendentes);
        if (kpiConc) kpiConc.textContent = String(concluidas);
    };

    const atualizarSeletorResponsaveis = async (idProcesso, idSelecionado = null) => {
        if (!campoResponsavel) return;
        campoResponsavel.innerHTML = '<option value="">Selecione um responsável autorizado...</option>';
        if (!idProcesso) return;

        let lista = membrosPorProcesso[String(idProcesso)];
        if (!lista) {
            try {
                const resp = await fetch(`/interno/tarefas/api/equipe/${encodeURIComponent(idProcesso)}`, {
                    headers: { "Accept": "application/json" }
                });
                if (resp.ok) {
                    lista = await resp.json();
                    membrosPorProcesso[String(idProcesso)] = lista;
                }
            } catch (_) {
                lista = [];
            }
        }
        (lista || []).forEach((m) => {
            const opt = document.createElement("option");
            opt.value = String(m.id);
            opt.textContent = `${m.nome} (${m.perfil})`;
            if (idSelecionado && String(idSelecionado) === String(m.id)) {
                opt.selected = true;
            }
            campoResponsavel.appendChild(opt);
        });
    };

    if (campoProcesso) {
        campoProcesso.addEventListener("change", () => {
            atualizarSeletorResponsaveis(campoProcesso.value, null);
        });
    }

    const abrirModalCriacao = () => {
        if (!modal || !formTarefa) return;
        formTarefa.reset();
        campoIdTarefa.value = "";
        modalTitulo.textContent = "Nova Tarefa";
        alertaErroModal.style.display = "none";
        if (campoProcesso.options.length > 1) {
            campoProcesso.selectedIndex = 1;
            atualizarSeletorResponsaveis(campoProcesso.value, null);
        } else {
            atualizarSeletorResponsaveis("", null);
        }
        modal.classList.add("open");
    };

    const abrirModalEdicao = async (card) => {
        if (!modal || !formTarefa) return;
        alertaErroModal.style.display = "none";
        modalTitulo.textContent = "Editar Tarefa";
        campoIdTarefa.value = card.dataset.id;
        campoTitulo.value = card.dataset.titulo || "";
        campoDescricao.value = card.dataset.descricao || "";
        campoDataLimite.value = card.dataset.limiteIso || "";
        campoProcesso.value = card.dataset.processoId || "";
        await atualizarSeletorResponsaveis(card.dataset.processoId, card.dataset.responsavelId);
        modal.classList.add("open");
    };

    document.getElementById("btnNovaTarefa")?.addEventListener("click", abrirModalCriacao);
    document.getElementById("btnFecharModalTarefa")?.addEventListener("click", () => modal.classList.remove("open"));
    document.getElementById("btnCancelarModalTarefa")?.addEventListener("click", () => modal.classList.remove("open"));

    const alterarStatusServidor = async (idTarefa, novoStatus) => {
        const body = new URLSearchParams({ status: novoStatus });
        const resp = await fetch(`/interno/tarefas/api/${encodeURIComponent(idTarefa)}/status`, {
            method: "POST",
            headers: {
                "Content-Type": "application/x-www-form-urlencoded;charset=UTF-8",
                "X-CSRF-Token": csrfToken,
                "Accept": "application/json"
            },
            body: body.toString()
        });
        const dados = await resp.json();
        if (!resp.ok || !dados.sucesso) {
            exibirFeedback(dados.mensagem || "Não foi possível atualizar o status.", true);
            return false;
        }
        renderizarOuAtualizarCard(dados.tarefa);
        exibirFeedback(dados.mensagem, false);
        return true;
    };

    const vincularEventosCard = (card) => {
        card.addEventListener("dragstart", (ev) => {
            card.classList.add("dragging");
            ev.dataTransfer.setData("text/plain", card.dataset.id);
        });
        card.addEventListener("dragend", () => {
            card.classList.remove("dragging");
        });

        const seletorStatus = card.querySelector(".status-mini-select");
        if (seletorStatus) {
            seletorStatus.addEventListener("change", async () => {
                const statusAnterior = card.dataset.status;
                const ok = await alterarStatusServidor(card.dataset.id, seletorStatus.value);
                if (!ok) {
                    seletorStatus.value = statusAnterior;
                }
            });
        }

        const btnEditar = card.querySelector(".btn-editar-tarefa");
        if (btnEditar) {
            btnEditar.addEventListener("click", () => abrirModalEdicao(card));
        }
    };

    const construirHtmlCard = (t) => {
        const div = document.createElement("article");
        div.className = "task-card";
        div.setAttribute("draggable", "true");
        div.id = `tarefa-card-${t.id}`;
        div.dataset.id = String(t.id);
        div.dataset.titulo = t.titulo;
        div.dataset.descricao = t.descricao;
        div.dataset.status = t.statusCodigo;
        div.dataset.limiteIso = t.dataLimiteIso;
        div.dataset.processoId = String(t.processoId);
        div.dataset.responsavelId = String(t.responsavelId);

        const botaoEditarHtml = podeCriarEditar
            ? `<button type="button" class="btn btn-ghost btn-sm btn-editar-tarefa" title="Editar tarefa">Editar</button>`
            : "";

        div.innerHTML = `
            <div class="task-urgency-bar urg-${escaparHtml(t.urgencia)}"></div>
            <h3 class="task-card-title">${escaparHtml(t.titulo)}</h3>
            <span class="task-card-process">${escaparHtml(t.processoCNJ)}</span>
            <p class="task-card-desc">${escaparHtml(t.descricao)}</p>
            <div class="task-deadline ${t.vencida ? 'overdue' : ''}">
                <span>Prazo: ${escaparHtml(t.dataLimiteFormatada)}${t.vencida ? ' (Vencido)' : ''}</span>
            </div>
            <div class="task-card-footer">
                <div class="task-assignee" title="Responsável: ${escaparHtml(t.responsavelNome)}">
                    <span class="avatar-circle avatar-blue">${escaparHtml(t.responsavelIniciais)}</span>
                    <span>${escaparHtml(t.responsavelNome)}</span>
                </div>
                <div class="task-controls">
                    <select class="status-mini-select" aria-label="Alterar status da tarefa">
                        <option value="ATRIBUIDA" ${t.statusCodigo === "ATRIBUIDA" ? "selected" : ""}>Atribuída</option>
                        <option value="EM_ANDAMENTO" ${t.statusCodigo === "EM_ANDAMENTO" ? "selected" : ""}>Em andamento</option>
                        <option value="CONCLUIDA" ${t.statusCodigo === "CONCLUIDA" ? "selected" : ""}>Concluída</option>
                    </select>
                    ${botaoEditarHtml}
                </div>
            </div>
        `;
        vincularEventosCard(div);
        return div;
    };

    const renderizarOuAtualizarCard = (t) => {
        const existente = document.getElementById(`tarefa-card-${t.id}`);
        if (existente) {
            existente.remove();
        }
        const colunaDestino = document.querySelector(`.kanban-cards[data-coluna-status="${t.statusCodigo}"]`);
        if (colunaDestino) {
            const novoCard = construirHtmlCard(t);
            colunaDestino.prepend(novoCard);
        }
        atualizarContadoresColunas();
    };

    document.querySelectorAll(".task-card").forEach(vincularEventosCard);

    document.querySelectorAll(".kanban-column").forEach((coluna) => {
        const areaCards = coluna.querySelector(".kanban-cards");
        const statusColuna = areaCards?.dataset.colunaStatus;
        if (!statusColuna) return;

        coluna.addEventListener("dragover", (ev) => {
            ev.preventDefault();
            coluna.classList.add("drag-over");
        });
        coluna.addEventListener("dragleave", () => {
            coluna.classList.remove("drag-over");
        });
        coluna.addEventListener("drop", async (ev) => {
            ev.preventDefault();
            coluna.classList.remove("drag-over");
            const idTarefa = ev.dataTransfer.getData("text/plain");
            const card = document.getElementById(`tarefa-card-${idTarefa}`);
            if (!card || card.dataset.status === statusColuna) {
                return;
            }
            await alterarStatusServidor(idTarefa, statusColuna);
        });
    });

    if (formTarefa) {
        formTarefa.addEventListener("submit", async (ev) => {
            ev.preventDefault();
            alertaErroModal.style.display = "none";

            const idEdicao = campoIdTarefa.value.trim();
            const url = idEdicao
                ? `/interno/tarefas/api/${encodeURIComponent(idEdicao)}/editar`
                : "/interno/tarefas/api/criar";

            const body = new URLSearchParams({
                titulo: campoTitulo.value,
                descricao: campoDescricao.value,
                dataLimite: campoDataLimite.value,
                idProcesso: campoProcesso.value,
                idResponsavel: campoResponsavel.value
            });

            try {
                const resp = await fetch(url, {
                    method: "POST",
                    headers: {
                        "Content-Type": "application/x-www-form-urlencoded;charset=UTF-8",
                        "X-CSRF-Token": csrfToken,
                        "Accept": "application/json"
                    },
                    body: body.toString()
                });
                const dados = await resp.json();
                if (!resp.ok || !dados.sucesso) {
                    alertaErroModal.textContent = dados.mensagem || "Verifique os campos obrigatórios.";
                    alertaErroModal.style.display = "flex";
                    return;
                }
                modal.classList.remove("open");
                renderizarOuAtualizarCard(dados.tarefa);
                exibirFeedback(dados.mensagem, false);
            } catch (_) {
                alertaErroModal.textContent = "Falha de comunicação ao salvar a tarefa.";
                alertaErroModal.style.display = "flex";
            }
        });
    }

    // Conexão Server-Sent Events para sincronização em tempo real entre sessões autorizadas (A.04 RN-4)
    if (window.EventSource) {
        const indicadorSse = document.getElementById("textoStatusSse");
        const sse = new EventSource("/interno/tarefas/eventos");
        sse.addEventListener("conectado", () => {
            if (indicadorSse) indicadorSse.textContent = "Tempo real ativo";
        });
        sse.addEventListener("tarefa-atualizada", (ev) => {
            try {
                const payload = JSON.parse(ev.data);
                if (!payload.visivelNoQuadro) {
                    document.getElementById(`tarefa-card-${payload.tarefaId}`)?.remove();
                    atualizarContadoresColunas();
                    return;
                }
                if (payload.tarefa) {
                    renderizarOuAtualizarCard(payload.tarefa);
                }
            } catch (_) {
            }
        });
        sse.onerror = () => {
            if (indicadorSse) indicadorSse.textContent = "Reconectando...";
        };
    }
});