const advogadoSelect = document.getElementById("advogadoSelect");
const modoDataJudSelect = document.getElementById("modoDataJudSelect");
const btnSincronizar = document.getElementById("btnSincronizar");
const btnApenasLocal = document.getElementById("btnApenasLocal");
const btnTestarNaoAutorizado = document.getElementById("btnTestarNaoAutorizado");

const syncStatusBadge = document.getElementById("syncStatusBadge");
const syncStatusText = document.getElementById("syncStatusText");
const originInfo = document.getElementById("originInfo");
const warningBanner = document.getElementById("warningBanner");
const errorBanner = document.getElementById("errorBanner");

const processosCount = document.getElementById("processosCount");
const emptyState = document.getElementById("emptyState");
const processosList = document.getElementById("processosList");

const detalhesPlaceholder = document.getElementById("detalhesPlaceholder");
const detalhesContent = document.getElementById("detalhesContent");
const detalheCnj = document.getElementById("detalheCnj");
const detalheTitulo = document.getElementById("detalheTitulo");
const detalheFase = document.getElementById("detalheFase");
const detalheAbertura = document.getElementById("detalheAbertura");
const detalheUltimaSync = document.getElementById("detalheUltimaSync");
const movimentacoesTimeline = document.getElementById("movimentacoesTimeline");

const FASE_LABELS = {
    POSTULATORIA: "Postulatória",
    INSTRUTORIA: "Instrutória",
    DECISORIA: "Decisória",
    RECURSAL: "Recursal",
    EXECUCAO: "Execução",
    ARQUIVADO: "Arquivado"
};

let selectedProcessoId = null;

function formatarDataHora(iso) {
    if (!iso) return "Nunca sincronizado";
    const dt = new Date(iso);
    if (Number.isNaN(dt.getTime())) return iso;
    return dt.toLocaleString("pt-BR");
}

function formatarData(isoDate) {
    if (!isoDate) return "-";
    const parts = isoDate.split("-");
    if (parts.length !== 3) return isoDate;
    return `${parts[2]}/${parts[1]}/${parts[0]}`;
}

function limparBanners() {
    warningBanner.classList.add("hidden");
    warningBanner.textContent = "";
    errorBanner.classList.add("hidden");
    errorBanner.textContent = "";
}

function limparDetalhes() {
    selectedProcessoId = null;
    detalhesContent.classList.add("hidden");
    detalhesPlaceholder.classList.remove("hidden");
    movimentacoesTimeline.innerHTML = "";
}

function atualizarBadgeSync(sincronizado, aviso) {
    syncStatusBadge.classList.remove("ok", "fallback");
    if (sincronizado && !aviso) {
        syncStatusBadge.classList.add("ok");
        syncStatusText.textContent = "Sincronizado";
    } else {
        syncStatusBadge.classList.add("fallback");
        syncStatusText.textContent = "Fallback (últimos dados salvos)";
    }
}

async function carregarAdvogados() {
    const resp = await fetch("/api/advogados");
    const data = await resp.json();

    advogadoSelect.innerHTML = "";
    (data.advogados || []).forEach((adv) => {
        const opt = document.createElement("option");
        opt.value = adv.id;
        opt.textContent = `${adv.nome} (${adv.email})`;
        advogadoSelect.appendChild(opt);
    });

    // Opção extra apenas para testar bloqueio de perfil não-advogado (Cliente id=4)
    const optCliente = document.createElement("option");
    optCliente.value = "4";
    optCliente.textContent = "João Pereira — Perfil CLIENTE (teste de bloqueio 403)";
    advogadoSelect.appendChild(optCliente);

    if (data.modoDataJud) {
        modoDataJudSelect.value = data.modoDataJud;
    }
}

async function carregarProcessos(sincronizar) {
    limparBanners();
    limparDetalhes();

    const idAdvogado = advogadoSelect.value;
    const modoDataJud = modoDataJudSelect.value;
    const url = `/api/processos?idAdvogado=${encodeURIComponent(idAdvogado)}&sincronizar=${sincronizar}&modoDataJud=${encodeURIComponent(modoDataJud)}`;

    const resp = await fetch(url);
    const data = await resp.json();

    if (!resp.ok) {
        processosList.innerHTML = "";
        processosCount.textContent = "0";
        emptyState.classList.add("hidden");
        errorBanner.textContent = data.erro || "Erro ao acessar a área de processos.";
        errorBanner.classList.remove("hidden");
        originInfo.textContent = "";
        syncStatusBadge.classList.remove("ok", "fallback");
        syncStatusText.textContent = "Acesso negado";
        return;
    }

    atualizarBadgeSync(data.sincronizado, data.aviso);
    originInfo.textContent = `Origem dos dados: ${data.origemDados || "-"} | Novas movimentações salvas nesta consulta: ${data.novasMovimentacoesSalvas ?? 0}`;

    if (data.aviso) {
        warningBanner.textContent = data.aviso;
        warningBanner.classList.remove("hidden");
    }

    const processos = data.processos || [];
    processosCount.textContent = String(processos.length);
    processosList.innerHTML = "";

    if (processos.length === 0) {
        emptyState.textContent = data.mensagem || "Não há processos em andamento para exibir.";
        emptyState.classList.remove("hidden");
        return;
    }

    emptyState.classList.add("hidden");

    processos.forEach((proc) => {
        const card = document.createElement("button");
        card.type = "button";
        card.className = "processo-card";
        card.dataset.processoId = String(proc.id);

        const faseLabel = FASE_LABELS[proc.faseAtual] || proc.faseAtual;
        card.innerHTML = `
            <div class="processo-card-top">
                <span class="mono">${proc.numeroCNJ}</span>
                <span class="fase-badge fase-${proc.faseAtual}">${faseLabel}</span>
            </div>
            <div class="processo-title">${proc.titulo}</div>
            <div class="processo-meta">Última sincronização: ${formatarDataHora(proc.ultimaAtualizacaoDataJud)}</div>
        `;

        card.addEventListener("click", () => selecionarProcesso(proc.id));
        processosList.appendChild(card);
    });
}

async function selecionarProcesso(idProcesso) {
    errorBanner.classList.add("hidden");
    const idAdvogado = advogadoSelect.value;

    document.querySelectorAll(".processo-card").forEach((el) => {
        el.classList.toggle("selected", el.dataset.processoId === String(idProcesso));
    });

    const resp = await fetch(`/api/processos/${encodeURIComponent(idProcesso)}?idAdvogado=${encodeURIComponent(idAdvogado)}`);
    const data = await resp.json();

    if (!resp.ok) {
        errorBanner.textContent = data.erro || "Acesso não autorizado ao processo.";
        errorBanner.classList.remove("hidden");
        return;
    }

    const proc = data.processo;
    const movs = data.movimentacoes || [];
    selectedProcessoId = proc.id;

    detalheCnj.textContent = proc.numeroCNJ;
    detalheTitulo.textContent = proc.titulo;
    detalheFase.textContent = FASE_LABELS[proc.faseAtual] || proc.faseAtual;
    detalheFase.className = `fase-badge fase-${proc.faseAtual}`;
    detalheAbertura.textContent = formatarData(proc.dataAbertura);
    detalheUltimaSync.textContent = formatarDataHora(proc.ultimaAtualizacaoDataJud);

    movimentacoesTimeline.innerHTML = "";
    if (movs.length === 0) {
        const li = document.createElement("li");
        li.className = "timeline-item";
        li.textContent = "Nenhuma movimentação registrada até o momento.";
        movimentacoesTimeline.appendChild(li);
    } else {
        movs.forEach((m) => {
            const li = document.createElement("li");
            li.className = "timeline-item";
            const faseLabel = FASE_LABELS[m.faseAssociada] || m.faseAssociada;
            li.innerHTML = `
                <div class="timeline-item-header">
                    <span>${formatarDataHora(m.dataHora)}</span>
                    <span class="fase-badge fase-${m.faseAssociada}">${faseLabel}</span>
                </div>
                <div class="timeline-item-desc">${m.descricao}</div>
            `;
            movimentacoesTimeline.appendChild(li);
        });
    }

    detalhesPlaceholder.classList.add("hidden");
    detalhesContent.classList.remove("hidden");
}

async function testarAcessoNaoAutorizado() {
    const idAdvogado = advogadoSelect.value;
    // Se Dra. Ana (1) ou Dra. Marina (3), tenta acessar processo 5 (do Dr. Carlos); se Dr. Carlos (2), tenta acessar processo 1 (da Dra. Ana)
    const idProcessoOutroAdvogado = idAdvogado === "2" ? 1 : 5;
    await selecionarProcesso(idProcessoOutroAdvogado);
}

btnSincronizar.addEventListener("click", () => carregarProcessos(true));
btnApenasLocal.addEventListener("click", () => carregarProcessos(false));
btnTestarNaoAutorizado.addEventListener("click", testarAcessoNaoAutorizado);
advogadoSelect.addEventListener("change", () => carregarProcessos(false));

(async function init() {
    await carregarAdvogados();
    await carregarProcessos(false);
})();
