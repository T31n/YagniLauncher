(() => {
  const ns = (window.ReleaseConsole = window.ReleaseConsole || {});

  const NAME_RE = /^[0-9]+\.[0-9]+\.[0-9]+(-[0-9A-Za-z.]+)?$/;
  const INTERNAL_PREFIX_RE = /^(chore|ci|refactor|build|test|docs|style)(\(.+\))?:/i;

  function parseGradleVersions(gradleText) {
    const codeMatch = gradleText.match(/versionCode\s*=\s*(\d+)/);
    const nameMatch = gradleText.match(/versionName\s*=\s*"([^"]+)"/);
    if (!codeMatch || !nameMatch) {
      throw new Error("Could not parse versionCode/versionName from app/build.gradle.kts");
    }
    return {
      code: Number(codeMatch[1]),
      name: nameMatch[1],
    };
  }

  function computeVersionName(currentName, bump, channel) {
    const [base, existingSuffix = ""] = currentName.split("-", 2);
    const parts = base.split(".").map(Number);
    if (parts.length !== 3 || parts.some(Number.isNaN)) {
      return currentName;
    }

    let [major, minor, patch] = parts;
    if (bump === "major") {
      major += 1;
      minor = 0;
      patch = 0;
    } else if (bump === "minor") {
      minor += 1;
      patch = 0;
    } else {
      patch += 1;
    }

    let suffix = "";
    if (channel === "keep") {
      suffix = existingSuffix;
    } else if (channel !== "stable") {
      suffix = channel;
    }

    return `${major}.${minor}.${patch}${suffix ? `-${suffix}` : ""}`;
  }

  function compareSemverTag(a, b) {
    const parse = (tag) => {
      const m = String(tag).match(/^v(\d+)\.(\d+)\.(\d+)(?:-(.+))?$/);
      if (!m) return null;
      return { major: +m[1], minor: +m[2], patch: +m[3], pre: m[4] || "" };
    };
    const pa = parse(a);
    const pb = parse(b);
    if (!pa && !pb) return String(a).localeCompare(String(b));
    if (!pa) return -1;
    if (!pb) return 1;
    if (pa.major !== pb.major) return pa.major - pb.major;
    if (pa.minor !== pb.minor) return pa.minor - pb.minor;
    if (pa.patch !== pb.patch) return pa.patch - pb.patch;
    if (!pa.pre && !pb.pre) return 0;
    if (!pa.pre) return 1;
    if (!pb.pre) return -1;
    return pa.pre.localeCompare(pb.pre, undefined, { numeric: true });
  }

  function findLatestTag(tagNames, latestReleaseTag) {
    const tagSet = new Set(tagNames);
    if (latestReleaseTag && tagSet.has(latestReleaseTag)) {
      return latestReleaseTag;
    }
    const sorted = [...tagNames].sort(compareSemverTag);
    return sorted.length ? sorted[sorted.length - 1] : null;
  }

  ns.version = {
    NAME_RE,
    INTERNAL_PREFIX_RE,
    parseGradleVersions,
    computeVersionName,
    compareSemverTag,
    findLatestTag,
  };
})();
