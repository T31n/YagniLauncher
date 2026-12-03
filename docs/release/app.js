(() => {
  const { version, api } = window.ReleaseConsole;

  const STORAGE_KEYS = {
    token: "yagni_release_gh_token",
    aiProvider: "yagni_release_ai_provider",
    aiKey: "yagni_release_ai_key",
    legacyGeminiKey: "yagni_release_gemini_key",
    aiModel: "yagni_release_ai_model",
    aiBaseUrl: "yagni_release_ai_base_url",
    repo: "yagni_release_repo",
    branch: "yagni_release_branch",
  };

  const savedProvider = localStorage.getItem(STORAGE_KEYS.aiProvider) || "gemini";
  const initialProvider = api.AI_PROVIDERS[savedProvider] ? savedProvider : "gemini";

  const state = {
    repo: localStorage.getItem(STORAGE_KEYS.repo) || "T31n/YagniLauncher",
    branch: localStorage.getItem(STORAGE_KEYS.branch) || "master",
    token: localStorage.getItem(STORAGE_KEYS.token) || "",
    aiProvider: initialProvider,
    aiKey:
      localStorage.getItem(STORAGE_KEYS.aiKey) ||
      localStorage.getItem(STORAGE_KEYS.legacyGeminiKey) ||
      "",
    aiModel:
      localStorage.getItem(STORAGE_KEYS.aiModel) ||
      api.AI_PROVIDERS[initialProvider].defaultModel,
    aiBaseUrl: localStorage.getItem(STORAGE_KEYS.aiBaseUrl) || "",
    currentName: null,
    currentCode: null,
    lastTag: null,
    existingTags: new Set(),
    commits: [],
    selectedBump: "patch",
    selectedChannel: "keep",
    pendingDryRun: false,
    pollTimer: null,
  };

  const $ = (id) => document.getElementById(id);

  const els = {
    repoBadge: $("repoBadge"),
    currentStateText: $("currentStateText"),
    refreshBtn: $("refreshBtn"),
    refreshLabel: $("refreshLabel"),
    globalBanner: $("globalBanner"),
    settingsCard: $("settingsCard"),
    settingsAuthBadge: $("settingsAuthBadge"),
    settingsAiBadge: $("settingsAiBadge"),
    versionCard: $("versionCard"),
    commitsCard: $("commitsCard"),
    runsCard: $("runsCard"),
    ghToken: $("ghToken"),
    toggleTokenVis: $("toggleTokenVis"),
    aiProviderSelect: $("aiProviderSelect"),
    aiApiKey: $("aiApiKey"),
    toggleAiKeyVis: $("toggleAiKeyVis"),
    aiModelInput: $("aiModelInput"),
    customEndpointRow: $("customEndpointRow"),
    aiBaseUrlInput: $("aiBaseUrlInput"),
    repoInput: $("repoInput"),
    branchInput: $("branchInput"),
    clearTokensBtn: $("clearTokensBtn"),
    saveSettingsBtn: $("saveSettingsBtn"),
    tagPreviewBadge: $("tagPreviewBadge"),
    channelPreviewBadge: $("channelPreviewBadge"),
    versionNameInput: $("versionNameInput"),
    versionNameHint: $("versionNameHint"),
    versionCodeInput: $("versionCodeInput"),
    versionCodeHint: $("versionCodeHint"),
    gradleDiffBox: $("gradleDiffBox"),
    lastTagLabel: $("lastTagLabel"),
    commitCountBadge: $("commitCountBadge"),
    commitList: $("commitList"),
    addUserCommitsBtn: $("addUserCommitsBtn"),
    addAllCommitsBtn: $("addAllCommitsBtn"),
    aiDraftBtn: $("aiDraftBtn"),
    copyPromptBtn: $("copyPromptBtn"),
    clearChangelogBtn: $("clearChangelogBtn"),
    changelogPathLabel: $("changelogPathLabel"),
    charCountLabel: $("charCountLabel"),
    changelogInput: $("changelogInput"),
    dryRunBtn: $("dryRunBtn"),
    publishBtn: $("publishBtn"),
    actionsLink: $("actionsLink"),
    runsList: $("runsList"),
    confirmDialog: $("confirmDialog"),
    confirmTitle: $("confirmTitle"),
    confirmMeta: $("confirmMeta"),
    confirmChangelog: $("confirmChangelog"),
    confirmCancelBtn: $("confirmCancelBtn"),
    confirmSubmitBtn: $("confirmSubmitBtn"),
  };

  function escapeHtml(str) {
    return String(str)
      .replace(/&/g, "&amp;")
      .replace(/</g, "&lt;")
      .replace(/>/g, "&gt;")
      .replace(/"/g, "&quot;");
  }

  function showBanner(html, tone = "") {
    els.globalBanner.className = "status-banner" + (tone ? ` ${tone}` : "");
    els.globalBanner.innerHTML = html;
    els.globalBanner.classList.remove("hidden");
  }

  function hideBanner() {
    els.globalBanner.classList.add("hidden");
  }

  function applyPresetButtons() {
    document.querySelectorAll(".bump-btn").forEach((btn) => {
      btn.classList.toggle("active", btn.dataset.bump === state.selectedBump);
    });
    document.querySelectorAll(".channel-btn").forEach((btn) => {
      btn.classList.toggle("active", btn.dataset.channel === state.selectedChannel);
    });
    if (state.currentName) {
      els.versionNameInput.value = version.computeVersionName(
        state.currentName,
        state.selectedBump,
        state.selectedChannel
      );
      updatePreview();
    }
  }

  function updatePreview() {
    const name = els.versionNameInput.value.trim();
    const codeStr = els.versionCodeInput.value.trim();
    const code = Number(codeStr);
    const tag = name ? `v${name}` : "—";
    const isPrerelease = name.includes("-");

    els.tagPreviewBadge.textContent = `Tag: ${tag}`;
    els.channelPreviewBadge.textContent = name
      ? isPrerelease ? "Pre-release" : "Stable release"
      : "—";
    els.channelPreviewBadge.className = "badge " + (name ? (isPrerelease ? "warn" : "success") : "");

    let nameValid = false;
    if (!name) {
      els.versionNameHint.textContent = "Format: X.Y.Z or X.Y.Z-suffix";
      els.versionNameHint.className = "hint";
    } else if (!version.NAME_RE.test(name)) {
      els.versionNameHint.textContent = "Invalid format. Expected e.g. 1.1.9 or 1.1.9-alpha";
      els.versionNameHint.className = "hint danger";
    } else if (state.existingTags.has(tag)) {
      els.versionNameHint.textContent = `Tag '${tag}' already exists on GitHub`;
      els.versionNameHint.className = "hint danger";
    } else {
      els.versionNameHint.textContent = `Valid tag: ${tag}`;
      els.versionNameHint.className = "hint success";
      nameValid = true;
    }

    let codeValid = false;
    if (!codeStr || !Number.isInteger(code) || code < 1) {
      els.versionCodeHint.textContent = "Enter a positive integer";
      els.versionCodeHint.className = "hint danger";
    } else if (state.currentCode !== null && code <= state.currentCode) {
      els.versionCodeHint.textContent = `Must be greater than current versionCode (${state.currentCode})`;
      els.versionCodeHint.className = "hint danger";
    } else {
      els.versionCodeHint.textContent =
        state.currentCode !== null ? `${state.currentCode} → ${code}` : `versionCode = ${code}`;
      els.versionCodeHint.className = "hint success";
      codeValid = true;
    }

    if (state.currentCode !== null && state.currentName !== null) {
      els.gradleDiffBox.innerHTML =
        `<span class="diff-del">-        versionCode = ${escapeHtml(state.currentCode)}</span>\n` +
        `<span class="diff-del">-        versionName = "${escapeHtml(state.currentName)}"</span>\n` +
        `<span class="diff-add">+        versionCode = ${escapeHtml(codeStr || "?")}</span>\n` +
        `<span class="diff-add">+        versionName = "${escapeHtml(name || "?")}"</span>`;
    }

    els.changelogPathLabel.textContent =
      `fastlane/metadata/android/en-US/changelogs/${codeStr || "—"}.txt`;

    const changelog = els.changelogInput.value.trim();
    const len = changelog.length;
    els.charCountLabel.textContent = `${len} / 500 chars`;
    if (len === 0) {
      els.charCountLabel.className = "hint no-margin";
    } else if (len > 500) {
      els.charCountLabel.className = "hint no-margin warn";
      els.charCountLabel.textContent = `${len} / 500 chars (exceeds Play Store 500-char limit)`;
    } else {
      els.charCountLabel.className = "hint no-margin success";
    }

    const canSubmit = nameValid && codeValid && len > 0;
    els.dryRunBtn.disabled = !canSubmit;
    els.publishBtn.disabled = !canSubmit;
  }

  function appendChangelogLines(lines) {
    if (!lines.length) return;
    const current = els.changelogInput.value.trimEnd();
    const existingSet = new Set(current.split("\n").map((line) => line.trim()));
    const toAdd = lines
      .map((line) => (line.startsWith("- ") ? line : `- ${line}`))
      .filter((line) => !existingSet.has(line.trim()));
    if (!toAdd.length) return;
    els.changelogInput.value = current ? `${current}\n${toAdd.join("\n")}` : toAdd.join("\n");
    updatePreview();
  }

  function renderCommits() {
    els.lastTagLabel.textContent = state.lastTag || "start";
    els.commitCountBadge.textContent = String(state.commits.length);
    if (!state.commits.length) {
      els.commitList.innerHTML =
        `<div class="commit-item empty">No new commits since ${escapeHtml(state.lastTag || "start")}.</div>`;
      return;
    }

    els.commitList.innerHTML = "";
    for (const commit of state.commits) {
      const item = document.createElement("div");
      item.className = "commit-item";
      item.innerHTML = `
        <span class="commit-sha">${escapeHtml(commit.sha.slice(0, 7))}</span>
        <span class="commit-msg">${escapeHtml(commit.subject)}</span>
        <span class="commit-add">+ Add</span>
      `;
      item.addEventListener("click", () => appendChangelogLines([commit.subject]));
      els.commitList.appendChild(item);
    }
  }

  function renderRuns(runs) {
    if (!runs || !runs.length) {
      els.runsList.innerHTML = `<div class="hint">No recent Release workflow runs found.</div>`;
      return;
    }
    els.runsList.innerHTML = runs
      .slice(0, 5)
      .map((run) => {
        const status = run.status === "completed" ? run.conclusion || "completed" : run.status;
        const tone =
          status === "success" ? "success"
            : status === "failure" || status === "cancelled" ? "danger"
            : "warn";
        const when = new Date(run.created_at).toLocaleString();
        return `
          <div class="run-row">
            <div>
              <a href="${escapeHtml(run.html_url)}" target="_blank" rel="noopener">#${run.run_number} ${escapeHtml(run.display_title || run.name)}</a>
              <span class="hint run-meta">${escapeHtml(run.event)} · ${escapeHtml(when)}</span>
            </div>
            <span class="badge ${tone}">${escapeHtml(status)}</span>
          </div>
        `;
      })
      .join("");
  }

  function renderSkeletons() {
    els.commitList.innerHTML = [70, 50, 80, 60]
      .map((w) => `<div class="skeleton-row"><span class="skeleton skeleton-sha"></span><span class="skeleton w-${w}"></span></div>`)
      .join("");
    els.runsList.innerHTML = [60, 50, 35]
      .map((w) => `<div class="skeleton-run"><span class="skeleton w-${w}"></span><span class="skeleton skeleton-badge"></span></div>`)
      .join("");
  }

  function setLoadingState(loading, isInitial) {
    els.refreshBtn.disabled = loading;
    els.refreshBtn.classList.toggle("is-loading", loading);
    els.refreshLabel.textContent = loading ? (isInitial ? "Syncing…" : "Refreshing…") : "Refresh";

    [els.versionCard, els.commitsCard, els.runsCard].forEach((card) => {
      card.classList.toggle("is-loading", loading);
      card.setAttribute("aria-busy", String(loading));
    });

    if (isInitial) {
      els.versionNameInput.disabled = loading;
      els.versionCodeInput.disabled = loading;
      els.addUserCommitsBtn.disabled = loading;
      els.addAllCommitsBtn.disabled = loading;
      document.querySelectorAll(".bump-btn, .channel-btn").forEach((btn) => {
        btn.disabled = loading;
      });
      if (loading) {
        renderSkeletons();
        els.currentStateText.innerHTML =
          `<span class="spinner" aria-hidden="true"></span><span>Syncing ${escapeHtml(state.repo)} (${escapeHtml(state.branch)})…</span>`;
      }
    }
  }

  async function loadRepoState() {
    const isInitial = state.currentCode === null;
    els.repoBadge.textContent = state.repo;
    els.actionsLink.href = `https://github.com/${state.repo}/actions/workflows/Release.yml`;
    setLoadingState(true, isInitial);

    try {
      const snapshot = await api.loadRepoSnapshot({
        repo: state.repo,
        branch: state.branch,
        token: state.token,
      });

      state.currentCode = snapshot.currentCode;
      state.currentName = snapshot.currentName;
      state.existingTags = snapshot.existingTags;
      state.lastTag = snapshot.lastTag;
      state.commits = snapshot.commits;

      els.versionNameInput.placeholder = "1.1.9-alpha";
      els.versionCodeInput.placeholder = String(state.currentCode + 1);
      els.currentStateText.innerHTML =
        `<span class="status-dot" aria-hidden="true"></span>` +
        `<span>Current: <strong>${escapeHtml(state.currentName)}</strong> (${escapeHtml(state.currentCode)}) on <code>${escapeHtml(state.branch)}</code>` +
        (state.lastTag ? ` · Latest tag: <code>${escapeHtml(state.lastTag)}</code>` : "") +
        `</span>`;

      els.versionCodeInput.value = String(state.currentCode + 1);
      applyPresetButtons();
      renderCommits();
      renderRuns(snapshot.runs);

      if (!state.token) {
        showBanner(
          `Connected in read-only mode. Expand <strong>⚙ Token &amp; Settings</strong> above and paste a fine-grained GitHub PAT to trigger releases.`,
          "warn"
        );
      } else {
        hideBanner();
      }
    } catch (err) {
      els.currentStateText.innerHTML =
        `<span class="status-dot danger" aria-hidden="true"></span><span>Couldn't sync repository state.</span>`;
      if (isInitial) {
        els.commitList.innerHTML =
          `<div class="commit-item empty">Failed to load commits. Check your network or token and try refreshing.</div>`;
        els.runsList.innerHTML = `<div class="hint">Failed to load recent workflow runs.</div>`;
      }
      showBanner(
        `Error loading repo state: <strong>${escapeHtml(err.message)}</strong> — click <strong>↻ Refresh</strong> to retry.`,
        "danger"
      );
    } finally {
      setLoadingState(false, isInitial);
    }
  }

  function buildAiPrompt() {
    const versionName = els.versionNameInput.value.trim() || "next release";
    const commitLines = state.commits.length
      ? state.commits.map((c) => `- ${c.subject}`).join("\n")
      : "(no commits listed)";
    return [
      `Write a concise, user-facing Fastlane Android changelog for Yagni Launcher ${versionName} based on these commits since ${state.lastTag || "the previous release"}.`,
      "",
      "Rules:",
      "- Plain text bullets starting with '- ' (no Markdown headings, no bold, no intro/outro text).",
      "- Keep the entire changelog under 480 characters total.",
      "- Focus on user-visible features and fixes; combine or skip purely internal refactors/CI/build commits.",
      "",
      "Commits:",
      commitLines,
    ].join("\n");
  }

  function openSettings() {
    els.settingsCard.open = true;
    els.settingsCard.scrollIntoView({ behavior: "smooth", block: "nearest" });
  }

  function updateSettingsSummary() {
    if (state.token) {
      els.settingsAuthBadge.textContent = "PAT saved";
      els.settingsAuthBadge.className = "badge success";
    } else {
      els.settingsAuthBadge.textContent = "Read-only";
      els.settingsAuthBadge.className = "badge warn";
    }

    const providerCfg = api.AI_PROVIDERS[state.aiProvider] || api.AI_PROVIDERS.gemini;
    const aiReady = state.aiProvider === "custom" ? Boolean(state.aiBaseUrl) : Boolean(state.aiKey);
    if (aiReady) {
      els.settingsAiBadge.textContent = `AI: ${providerCfg.label}`;
      els.settingsAiBadge.className = "badge success";
    } else {
      els.settingsAiBadge.textContent = "AI: Off";
      els.settingsAiBadge.className = "badge";
    }
  }

  async function handleAiDraft() {
    const providerCfg = api.AI_PROVIDERS[state.aiProvider] || api.AI_PROVIDERS.gemini;
    if (providerCfg.keyRequired && !state.aiKey) {
      openSettings();
      showBanner(
        `Add an API key for <strong>${escapeHtml(providerCfg.label)}</strong> in <strong>⚙ Token &amp; Settings</strong> to use in-page AI drafting, or click <strong>📋 Copy AI Prompt</strong> to use any AI tool without a key.`,
        "warn"
      );
      return;
    }
    if (state.aiProvider === "custom" && !state.aiBaseUrl) {
      openSettings();
      showBanner("Enter a Custom Chat Completions Endpoint URL in <strong>⚙ Token &amp; Settings</strong> first.", "warn");
      return;
    }
    if (!state.commits.length) {
      showBanner("No commits since the latest tag to summarize.", "warn");
      return;
    }

    els.aiDraftBtn.disabled = true;
    els.aiDraftBtn.textContent = "✨ Drafting…";
    try {
      const drafted = await api.draftChangelogWithAi({
        provider: state.aiProvider,
        apiKey: state.aiKey,
        model: state.aiModel,
        customUrl: state.aiBaseUrl,
        prompt: buildAiPrompt(),
      });
      els.changelogInput.value = drafted;
      updatePreview();
      showBanner(`Drafted changelog with ${escapeHtml(providerCfg.label)} — review and edit before releasing.`, "success");
    } catch (err) {
      showBanner(`AI draft failed: <strong>${escapeHtml(err.message)}</strong>`, "danger");
    } finally {
      els.aiDraftBtn.disabled = false;
      els.aiDraftBtn.textContent = "✨ Draft with AI";
    }
  }

  function openConfirm(dryRun) {
    if (!state.token) {
      openSettings();
      showBanner("Please save your GitHub PAT in <strong>⚙ Token &amp; Settings</strong> first.", "warn");
      return;
    }
    const name = els.versionNameInput.value.trim();
    const code = els.versionCodeInput.value.trim();
    const changelog = els.changelogInput.value.trim();
    const tag = `v${name}`;
    const channel = name.includes("-") ? "Pre-release" : "Stable release";

    state.pendingDryRun = dryRun;
    els.confirmTitle.textContent = dryRun ? `Confirm Dry Run (${tag})` : `Confirm Release (${tag})`;
    els.confirmSubmitBtn.textContent = dryRun ? "Run Dry Run" : "Publish Release";
    els.confirmMeta.innerHTML =
      `<strong>Branch:</strong> <code>${escapeHtml(state.branch)}</code> · ` +
      `<strong>Tag:</strong> <code>${escapeHtml(tag)}</code> · ` +
      `<strong>versionCode:</strong> <code>${escapeHtml(code)}</code> · ` +
      `<strong>Channel:</strong> ${escapeHtml(channel)}<br/>` +
      `<strong>File:</strong> <code>fastlane/metadata/android/en-US/changelogs/${escapeHtml(code)}.txt</code> (${changelog.length} chars)` +
      (dryRun
        ? `<br/><em>Dry run will only generate a workflow summary preview without building, committing, or publishing.</em>`
        : "");
    els.confirmChangelog.textContent = changelog;
    els.confirmDialog.showModal();
  }

  async function handleDispatch() {
    const versionName = els.versionNameInput.value.trim();
    const versionCode = els.versionCodeInput.value.trim();
    const changelog = els.changelogInput.value.trim();
    const dryRun = state.pendingDryRun;
    const dispatchedAt = Date.now() - 5000;

    els.confirmDialog.close();
    els.dryRunBtn.disabled = true;
    els.publishBtn.disabled = true;

    try {
      await api.dispatchRelease({
        repo: state.repo,
        branch: state.branch,
        token: state.token,
        versionName,
        versionCode,
        changelog,
        dryRun,
      });

      showBanner(
        `Dispatched <strong>${dryRun ? "Dry Run" : `Release v${escapeHtml(versionName)}`}</strong>! Waiting for GitHub Actions to start…`,
        "warn"
      );
      startPollingRun(dispatchedAt, versionName, dryRun);
    } catch (err) {
      showBanner(
        `Failed to dispatch workflow: <strong>${escapeHtml(err.message)}</strong> (check that your PAT has <code>Actions: Read and write</code>).`,
        "danger"
      );
      updatePreview();
    }
  }

  function startPollingRun(dispatchedAt, versionName, dryRun) {
    if (state.pollTimer) clearInterval(state.pollTimer);
    let attempts = 0;

    const poll = async () => {
      attempts += 1;
      try {
        const runs = await api.fetchDispatchRuns({ repo: state.repo, token: state.token });
        renderRuns(runs);

        const match = runs.find((r) => new Date(r.created_at).getTime() >= dispatchedAt);
        if (match) {
          const link = `<a href="${escapeHtml(match.html_url)}" target="_blank" rel="noopener">Run #${match.run_number} ↗</a>`;
          if (match.status !== "completed") {
            showBanner(`Workflow ${link} is <strong>${escapeHtml(match.status)}</strong>…`, "warn");
          } else {
            clearInterval(state.pollTimer);
            state.pollTimer = null;
            if (match.conclusion === "success") {
              const releaseLink = dryRun
                ? ""
                : ` · <a href="https://github.com/${escapeHtml(state.repo)}/releases/tag/v${encodeURIComponent(versionName)}" target="_blank" rel="noopener">View GitHub Release v${escapeHtml(versionName)} ↗</a>`;
              showBanner(
                `✅ ${dryRun ? "Dry run" : `Release v${escapeHtml(versionName)}`} succeeded! (${link}${releaseLink})`,
                "success"
              );
              if (!dryRun) loadRepoState();
            } else {
              showBanner(
                `❌ Workflow ${link} finished with status <strong>${escapeHtml(match.conclusion || "failed")}</strong>.`,
                "danger"
              );
            }
            updatePreview();
          }
        } else if (attempts >= 40) {
          clearInterval(state.pollTimer);
          state.pollTimer = null;
          updatePreview();
        }
      } catch {
        // Transient poll error; retry on next interval
      }
    };

    setTimeout(poll, 2500);
    state.pollTimer = setInterval(poll, 6000);
  }

  function syncAiProviderFields(resetModel = false) {
    const provider = els.aiProviderSelect.value;
    const cfg = api.AI_PROVIDERS[provider] || api.AI_PROVIDERS.gemini;
    els.aiApiKey.placeholder = cfg.keyPlaceholder;
    els.aiModelInput.placeholder = cfg.defaultModel;
    if (resetModel || !els.aiModelInput.value.trim()) {
      els.aiModelInput.value = cfg.defaultModel;
    }
    els.customEndpointRow.classList.toggle("hidden", provider !== "custom");
  }

  function init() {
    els.ghToken.value = state.token;
    els.aiProviderSelect.value = state.aiProvider;
    els.aiApiKey.value = state.aiKey;
    els.aiModelInput.value = state.aiModel;
    els.aiBaseUrlInput.value = state.aiBaseUrl;
    els.repoInput.value = state.repo;
    els.branchInput.value = state.branch;
    syncAiProviderFields(false);
    updateSettingsSummary();

    els.toggleTokenVis.addEventListener("click", () => {
      els.ghToken.type = els.ghToken.type === "password" ? "text" : "password";
    });

    els.toggleAiKeyVis.addEventListener("click", () => {
      els.aiApiKey.type = els.aiApiKey.type === "password" ? "text" : "password";
    });

    els.aiProviderSelect.addEventListener("change", () => {
      syncAiProviderFields(true);
    });

    els.saveSettingsBtn.addEventListener("click", () => {
      state.token = els.ghToken.value.trim();
      state.aiProvider = els.aiProviderSelect.value;
      state.aiKey = els.aiApiKey.value.trim();
      state.aiModel =
        els.aiModelInput.value.trim() ||
        (api.AI_PROVIDERS[state.aiProvider] || api.AI_PROVIDERS.gemini).defaultModel;
      state.aiBaseUrl = els.aiBaseUrlInput.value.trim();
      state.repo = els.repoInput.value.trim() || "T31n/YagniLauncher";
      state.branch = els.branchInput.value.trim() || "master";

      localStorage.setItem(STORAGE_KEYS.token, state.token);
      localStorage.setItem(STORAGE_KEYS.aiProvider, state.aiProvider);
      localStorage.setItem(STORAGE_KEYS.aiKey, state.aiKey);
      localStorage.removeItem(STORAGE_KEYS.legacyGeminiKey);
      localStorage.setItem(STORAGE_KEYS.aiModel, state.aiModel);
      localStorage.setItem(STORAGE_KEYS.aiBaseUrl, state.aiBaseUrl);
      localStorage.setItem(STORAGE_KEYS.repo, state.repo);
      localStorage.setItem(STORAGE_KEYS.branch, state.branch);

      updateSettingsSummary();
      els.settingsCard.open = false;
      loadRepoState();
    });

    els.clearTokensBtn.addEventListener("click", () => {
      state.token = "";
      state.aiKey = "";
      els.ghToken.value = "";
      els.aiApiKey.value = "";
      localStorage.removeItem(STORAGE_KEYS.token);
      localStorage.removeItem(STORAGE_KEYS.aiKey);
      localStorage.removeItem(STORAGE_KEYS.legacyGeminiKey);
      updateSettingsSummary();
      showBanner("Saved API tokens cleared from this browser.", "warn");
    });

    els.refreshBtn.addEventListener("click", loadRepoState);

    document.querySelectorAll(".bump-btn").forEach((btn) => {
      btn.addEventListener("click", () => {
        state.selectedBump = btn.dataset.bump;
        applyPresetButtons();
      });
    });

    document.querySelectorAll(".channel-btn").forEach((btn) => {
      btn.addEventListener("click", () => {
        state.selectedChannel = btn.dataset.channel;
        applyPresetButtons();
      });
    });

    els.versionNameInput.addEventListener("input", () => {
      document.querySelectorAll(".bump-btn, .channel-btn").forEach((b) => b.classList.remove("active"));
      updatePreview();
    });
    els.versionCodeInput.addEventListener("input", updatePreview);
    els.changelogInput.addEventListener("input", updatePreview);

    els.addUserCommitsBtn.addEventListener("click", () => {
      const filtered = state.commits
        .map((c) => c.subject)
        .filter((s) => !version.INTERNAL_PREFIX_RE.test(s) && !/^Bump version to /i.test(s));
      appendChangelogLines(filtered);
    });

    els.addAllCommitsBtn.addEventListener("click", () => {
      appendChangelogLines(state.commits.map((c) => c.subject));
    });

    els.copyPromptBtn.addEventListener("click", async () => {
      try {
        await navigator.clipboard.writeText(buildAiPrompt());
        els.copyPromptBtn.textContent = "✓ Copied!";
        setTimeout(() => {
          els.copyPromptBtn.textContent = "📋 Copy AI Prompt";
        }, 1800);
      } catch {
        showBanner("Could not access clipboard — please copy manually.", "warn");
      }
    });

    els.aiDraftBtn.addEventListener("click", handleAiDraft);
    els.clearChangelogBtn.addEventListener("click", () => {
      els.changelogInput.value = "";
      updatePreview();
    });

    els.dryRunBtn.addEventListener("click", () => openConfirm(true));
    els.publishBtn.addEventListener("click", () => openConfirm(false));
    els.confirmCancelBtn.addEventListener("click", () => els.confirmDialog.close());
    els.confirmSubmitBtn.addEventListener("click", handleDispatch);

    loadRepoState();
  }

  init();
})();
