document.addEventListener("DOMContentLoaded", () => {
    const linhas = document.querySelectorAll("tr[data-processo-id]");
    const containerDetalhe = document.getElementById("painelDetalhesProcesso");

    if (!linhas.length || !containerDetalhe) {
        return;
    }

    const classeBadgePorFase = (fase) => {
        switch (fase) {
            case "POSTULATORIA": return "badge-blue";
            case "INSTRUTORIA": return "badge-cyan";
            case "DECISORIA": return "badge-amber";
            case "RECURSAL": return "badge-amber";
            case "EXECUCAO": return "badge-green";
            case "ARQUIVADO": return "badge-gray";
            default: return "badge-blue";
        }
    };

    const escaparHtml = (str) => {
        const div = document.createElement("div");
        div.textContent = str ?? "";
        return div.innerHTML;
    };

    linhas.forEach((linha) => {
        linha.addEventListener("click", async (ev) => {
            if (ev.target.closest("a")) {
                return;
            }
            const id = linha.getAttribute("data-processo-id");
            linhas.forEach(l => l.classList.remove("selected-row"));
            linha.classList.add("selected-row");

            try {
                const resp = await fetch(`/interno/processos/api/${encodeURIComponent(id)}`, {
                    headers: { "Accept": "application/json" }
                });
                if (!resp.ok) {
                    return;
                }
                const p = await resp.json();
                const movsHtml = (p.movimentacoes && p.movimentacoes.length > 0)
                    ? p.movimentacoes.map(m => `
                        <div class="timeline-item">
                            <time>${escaparHtml(m.dataHoraFormatada)} • Origem: ${escaparHtml(m.origem)}</time>
                            <p>${escaparHtml(m.descricao)}</p>
                            <span class="badge ${classeBadgePorFase(m.faseCodigo)}">${escaparHtml(m.faseDescricao)}</span>
                        </div>
                    `).join("")
                    : `<p style="color: var(--text-secondary);">Nenhuma movimentação registrada para este processo.</p>`;

                containerDetalhe.innerHTML = `
                    <div class="panel-header">
                        <h2>Detalhes do Processo</h2>
                        <span class="badge ${classeBadgePorFase(p.faseCodigo)}">${escaparHtml(p.faseDescricao)}</span>
                    </div>
                    <div class="processo-detail-body">
                        <span class="cnj-code">${escaparHtml(p.numeroCNJ)}</span>
                        <h3 style="margin: 6px 0 8px 0; font-size: 16px;">${escaparHtml(p.titulo)}</h3>
                        <p style="margin: 0; color: var(--text-secondary); font-size: 13px;">${escaparHtml(p.descricao || "")}</p>
                        <div class="meta-grid">
                            <div class="meta-item">
                                <span>Tribunal / Classe</span>
                                <strong>${escaparHtml(p.tribunal)} — ${escaparHtml(p.classeProcessual || "-")}</strong>
                            </div>
                            <div class="meta-item">
                                <span>Cliente Vinculado</span>
                                <strong>${escaparHtml(p.clienteNome || "Não vinculado")}</strong>
                            </div>
                            <div class="meta-item">
                                <span>Advogado Responsável</span>
                                <strong>${escaparHtml(p.advogadoResponsavelNome || "-")}</strong>
                            </div>
                            <div class="meta-item">
                                <span>Última Sincronização DataJud</span>
                                <strong>${escaparHtml(p.ultimaSincronizacao)}</strong>
                            </div>
                        </div>
                        <h4 style="margin: 0 0 10px 0; font-size: 13.5px;">Histórico de Movimentações Processuais</h4>
                        <div class="timeline-list">${movsHtml}</div>
                    </div>
                `;
            } catch (_) {
                window.location.href = `/interno/processos?processoId=${encodeURIComponent(id)}`;
            }
        });
    });
});
