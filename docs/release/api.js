(() => {
  const ns = (window.ReleaseConsole = window.ReleaseConsole || {});

  function decodeBase64Utf8(b64) {
    const clean = b64.replace(/\s/g, "");
    const bytes = Uint8Array.from(atob(clean), (c) => c.charCodeAt(0));
    return new TextDecoder("utf-8").decode(bytes);
  }

  async function ghFetch(path, token, options = {}) {
    const headers = {
      Accept: "application/vnd.github+json",
      "X-GitHub-Api-Version": "2022-11-28",
      ...(options.headers || {}),
    };
    if (token) {
      headers.Authorization = `Bearer ${token}`;
    }

    const res = await fetch(`https://api.github.com${path}`, {
      ...options,
      headers,
    });
    if (res.status === 204) return null;

    const text = await res.text();
    let data = null;
    try {
      data = text ? JSON.parse(text) : null;
    } catch {
      data = text;
    }

    if (!res.ok) {
      const err = new Error((data && data.message) || `HTTP ${res.status}`);
      err.status = res.status;
      throw err;
    }
    return data;
  }

  async function loadRepoSnapshot({ repo, branch, token }) {
    const { parseGradleVersions, findLatestTag } = ns.version;

    const [gradleRes, tagsRes, releasesRes, runsRes] = await Promise.all([
      ghFetch(`/repos/${repo}/contents/app/build.gradle.kts?ref=${encodeURIComponent(branch)}`, token),
      ghFetch(`/repos/${repo}/tags?per_page=100`, token),
      ghFetch(`/repos/${repo}/releases?per_page=1`, token).catch(() => null),
      ghFetch(`/repos/${repo}/actions/workflows/Release.yml/runs?per_page=5`, token).catch(() => null),
    ]);

    const gradleText = decodeBase64Utf8(gradleRes.content);
    const { code: currentCode, name: currentName } = parseGradleVersions(gradleText);

    const tagNames = (tagsRes || []).map((t) => t.name);
    const latestReleaseTag = releasesRes && releasesRes[0] && releasesRes[0].tag_name;
    const lastTag = findLatestTag(tagNames, latestReleaseTag);

    let commits = [];
    if (lastTag) {
      const cmp = await ghFetch(
        `/repos/${repo}/compare/${encodeURIComponent(lastTag)}...${encodeURIComponent(branch)}`,
        token
      );
      commits = (cmp.commits || [])
        .map((c) => ({
          sha: c.sha,
          subject: (c.commit.message || "").split("\n")[0].trim(),
        }))
        .reverse();
    } else {
      const recent = await ghFetch(
        `/repos/${repo}/commits?sha=${encodeURIComponent(branch)}&per_page=20`,
        token
      );
      commits = (recent || []).map((c) => ({
        sha: c.sha,
        subject: (c.commit.message || "").split("\n")[0].trim(),
      }));
    }

    return {
      currentCode,
      currentName,
      existingTags: new Set(tagNames),
      lastTag,
      commits,
      runs: (runsRes && runsRes.workflow_runs) || [],
    };
  }

  async function dispatchRelease({ repo, branch, token, versionName, versionCode, changelog, dryRun }) {
    return ghFetch(`/repos/${repo}/actions/workflows/Release.yml/dispatches`, token, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        ref: branch,
        inputs: {
          version_name: versionName,
          version_code: versionCode,
          changelog,
          dry_run: String(dryRun),
        },
      }),
    });
  }

  async function fetchDispatchRuns({ repo, token }) {
    const res = await ghFetch(
      `/repos/${repo}/actions/workflows/Release.yml/runs?event=workflow_dispatch&per_page=5`,
      token
    );
    return (res && res.workflow_runs) || [];
  }

  const AI_PROVIDERS = {
    gemini: {
      label: "Google Gemini",
      defaultModel: "gemini-2.5-flash",
      keyPlaceholder: "AIza...",
      keyRequired: true,
    },
    openai: {
      label: "OpenAI",
      endpoint: "https://api.openai.com/v1/chat/completions",
      defaultModel: "gpt-4o-mini",
      keyPlaceholder: "sk-...",
      keyRequired: true,
    },
    openrouter: {
      label: "OpenRouter",
      endpoint: "https://openrouter.ai/api/v1/chat/completions",
      defaultModel: "google/gemini-2.5-flash",
      keyPlaceholder: "sk-or-...",
      keyRequired: true,
    },
    groq: {
      label: "Groq",
      endpoint: "https://api.groq.com/openai/v1/chat/completions",
      defaultModel: "llama-3.3-70b-versatile",
      keyPlaceholder: "gsk_...",
      keyRequired: true,
    },
    custom: {
      label: "Custom (OpenAI-compatible)",
      endpoint: "",
      defaultModel: "gpt-4o-mini",
      keyPlaceholder: "Optional bearer token...",
      keyRequired: false,
    },
  };

  function stripCodeFences(text) {
    return text.replace(/^```[a-z]*\n?/i, "").replace(/\n?```$/, "").trim();
  }

  async function draftChangelogWithAi({ provider, apiKey, model, customUrl, prompt }) {
    const config = AI_PROVIDERS[provider] || AI_PROVIDERS.gemini;
    const chosenModel = (model || config.defaultModel || "").trim();
    if (!chosenModel) {
      throw new Error("AI model name cannot be empty");
    }

    if (provider === "gemini") {
      const res = await fetch(
        `https://generativelanguage.googleapis.com/v1beta/models/${encodeURIComponent(chosenModel)}:generateContent?key=${encodeURIComponent(apiKey)}`,
        {
          method: "POST",
          headers: { "Content-Type": "application/json" },
          body: JSON.stringify({
            contents: [{ parts: [{ text: prompt }] }],
          }),
        }
      );
      const data = await res.json();
      if (!res.ok) {
        throw new Error((data.error && data.error.message) || `HTTP ${res.status}`);
      }
      const text =
        data.candidates?.[0]?.content?.parts
          ?.map((p) => p.text || "")
          .join("")
          .trim() || "";
      if (!text) {
        throw new Error("Empty response from Gemini");
      }
      return stripCodeFences(text);
    }

    const endpoint = provider === "custom" ? (customUrl || "").trim() : config.endpoint;
    if (!/^https?:\/\//i.test(endpoint)) {
      throw new Error("Enter a valid http(s) endpoint URL for the custom AI provider");
    }

    const headers = { "Content-Type": "application/json" };
    if (apiKey) {
      headers.Authorization = `Bearer ${apiKey}`;
    }
    if (provider === "openrouter") {
      headers["X-Title"] = "Yagni Launcher Release Console";
    }

    const res = await fetch(endpoint, {
      method: "POST",
      headers,
      body: JSON.stringify({
        model: chosenModel,
        messages: [{ role: "user", content: prompt }],
        temperature: 0.3,
      }),
    });
    const data = await res.json();
    if (!res.ok) {
      throw new Error((data.error && data.error.message) || data.message || `HTTP ${res.status}`);
    }
    const content = data.choices?.[0]?.message?.content;
    const text = typeof content === "string" ? content.trim() : "";
    if (!text) {
      throw new Error(`Empty response from ${config.label}`);
    }
    return stripCodeFences(text);
  }

  ns.api = {
    AI_PROVIDERS,
    loadRepoSnapshot,
    dispatchRelease,
    fetchDispatchRuns,
    draftChangelogWithAi,
  };
})();
