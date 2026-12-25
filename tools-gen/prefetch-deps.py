#!/usr/bin/env python3
"""把 Gradle 构建需要的全部依赖预下载到本地 Maven 仓库。

原因：本机 Java 进程的 TCP 被策略拦截（other_tcp=Deny），Gradle 无法联网下载依赖；
Python/curl 可通过代理联网。因此构建时用 Python 按 POM 依赖图递归抓取，
Gradle 只读本地仓库离线构建。只抓 POM（不抓 .module），Gradle 回退到 POM 元数据。
"""
import os, re, sys, time, urllib.request, urllib.error
import xml.etree.ElementTree as ET
from concurrent.futures import ThreadPoolExecutor

REPOS = [
    "https://dl.google.com/dl/android/maven2",
    "https://repo.maven.apache.org/maven2",
    "https://plugins.gradle.org/m2",
]
LOCAL = os.path.expanduser("~/workspace/tools/local-maven")
NS = {"m": "http://maven.apache.org/POM/4.0.0"}

opener = urllib.request.build_opener(urllib.request.ProxyHandler())
HEADERS = {"User-Agent": "Mozilla/5.0 (local-maven-prefetch)"}

ROOTS = [
    # Gradle 插件 marker + 本体
    ("com.android.application", "com.android.application.gradle.plugin", "8.5.2"),
    ("org.jetbrains.kotlin.android", "org.jetbrains.kotlin.android.gradle.plugin", "2.0.20"),
    ("org.jetbrains.kotlin.plugin.compose", "org.jetbrains.kotlin.plugin.compose.gradle.plugin", "2.0.20"),
    ("com.android.tools.build", "gradle", "8.5.2"),
    ("org.jetbrains.kotlin", "kotlin-gradle-plugin", "2.0.20"),
    ("org.jetbrains.kotlin", "compose-compiler-gradle-plugin", "2.0.20"),
    ("org.jetbrains.kotlin", "kotlin-compose-compiler-plugin-embeddable", "2.0.20"),
    ("org.jetbrains.kotlin", "kotlin-compiler-embeddable", "2.0.20"),
    ("org.jetbrains.kotlin", "kotlin-stdlib", "2.0.20"),
    # App 依赖
    ("androidx.core", "core-ktx", "1.13.1"),
    ("androidx.activity", "activity-compose", "1.9.2"),
    ("androidx.compose", "compose-bom", "2024.09.00"),
    ("androidx.compose.ui", "ui", "1.7.2"),
    ("androidx.compose.ui", "ui-graphics", "1.7.2"),
    ("androidx.compose.material3", "material3", "1.3.0"),
    ("androidx.lifecycle", "lifecycle-runtime-ktx", "2.8.4"),
    # AGP 运行时工具
    ("com.android.tools.build", "aapt2-proto", "8.5.2-11315950"),
]

# (group, artifact, version, classifier)
CLASSIFIER_ROOTS = [
    ("com.android.tools.build", "aapt2", "8.5.2-11315950", "linux"),
]

def path_for(g, a, v, filename):
    return os.path.join(LOCAL, g.replace(".", "/"), a, v, filename)

def fetch(url):
    req = urllib.request.Request(url, headers=HEADERS)
    with opener.open(req, timeout=60) as resp:
        return resp.read()

def download(g, a, v, filename):
    """下载到本地仓库，返回 True/False。已存在则跳过。"""
    dest = path_for(g, a, v, filename)
    if os.path.exists(dest) and os.path.getsize(dest) > 0:
        return True
    rel = f"{g.replace('.', '/')}/{a}/{v}/{filename}"
    for repo in REPOS:
        try:
            data = fetch(f"{repo}/{rel}")
            os.makedirs(os.path.dirname(dest), exist_ok=True)
            with open(dest, "wb") as f:
                f.write(data)
            return True
        except Exception:
            continue
    return False

pom_cache = {}

def load_pom(g, a, v):
    key = (g, a, v)
    if key in pom_cache:
        return pom_cache[key]
    filename = f"{a}-{v}.pom"
    if not download(g, a, v, filename):
        pom_cache[key] = None
        return None
    try:
        root = ET.parse(path_for(g, a, v, filename)).getroot()
    except Exception as e:
        print(f"POM parse fail {g}:{a}:{v}: {e}", file=sys.stderr)
        root = None
    pom_cache[key] = root
    return root

def text(el, tag):
    child = el.find(f"m:{tag}", NS) if el is not None else None
    return child.text.strip() if child is not None and child.text else None

def interpolate(value, props):
    if value is None:
        return None
    for _ in range(10):
        m = re.search(r"\$\{([^}]+)\}", value)
        if not m:
            break
        replacement = props.get(m.group(1))
        if replacement is None:
            break
        value = value[:m.start()] + replacement + value[m.end():]
    return value

def pom_model(g, a, v, depth=0):
    """返回 (properties, dependencyManagement dict, dependencies list, packaging)"""
    root = load_pom(g, a, v)
    if root is None:
        return {}, {}, [], "jar"
    props = {"project.groupId": g, "project.artifactId": a, "project.version": v,
             "pom.groupId": g, "pom.artifactId": a, "pom.version": v}
    dep_mgmt = {}
    deps = []

    parent = root.find("m:parent", NS)
    if parent is not None and depth < 8:
        pg = text(parent, "groupId"); pa = text(parent, "artifactId"); pv = text(parent, "version")
        if pg and pa and pv:
            p_props, p_mgmt, _, _ = pom_model(pg, pa, pv, depth + 1)
            props.update(p_props)
            dep_mgmt.update(p_mgmt)
            props.update({"project.groupId": g, "project.artifactId": a,
                          "project.version": v, "pom.version": v,
                          "project.parent.version": pv, "parent.version": pv})

    props_el = root.find("m:properties", NS)
    if props_el is not None:
        for child in props_el:
            tag = child.tag.split("}")[-1]
            if child.text:
                props[tag] = child.text.strip()
    # 属性值本身可能引用其他属性
    for k in list(props):
        props[k] = interpolate(props[k], props)

    dm = root.find("m:dependencyManagement/m:dependencies", NS)
    if dm is not None:
        for dep in dm.findall("m:dependency", NS):
            dg = interpolate(text(dep, "groupId"), props)
            da = interpolate(text(dep, "artifactId"), props)
            dv = interpolate(text(dep, "version"), props)
            scope = text(dep, "scope")
            dtype = text(dep, "type") or "jar"
            if scope == "import" and dtype == "pom" and dg and da and dv:
                _, imported, _, _ = pom_model(dg, da, dv, depth + 1)
                for k2, v2 in imported.items():
                    dep_mgmt.setdefault(k2, v2)
                # BOM 本身也要进本地仓库
                download(dg, da, dv, f"{da}-{dv}.pom")
            elif dg and da and dv:
                dep_mgmt[(dg, da)] = dv

    deps_el = root.find("m:dependencies", NS)
    if deps_el is not None:
        for dep in deps_el.findall("m:dependency", NS):
            dg = interpolate(text(dep, "groupId"), props)
            da = interpolate(text(dep, "artifactId"), props)
            dv = interpolate(text(dep, "version"), props)
            scope = text(dep, "scope") or "compile"
            dtype = text(dep, "type") or "jar"
            classifier = interpolate(text(dep, "classifier"), props)
            if not dg or not da:
                continue
            if dv is None:
                dv = dep_mgmt.get((dg, da))
            if dv is None:
                continue
            if scope in ("test", "provided", "system"):
                continue
            deps.append((dg, da, dv, dtype, classifier))

    packaging = text(root, "packaging") or "jar"
    return props, dep_mgmt, deps, packaging

def version_key(v):
    parts = re.split(r"[.\-_]", v)
    key = []
    for p in parts:
        if p.isdigit():
            key.append((1, int(p), ""))
        else:
            rank = {"alpha": 0, "beta": 1, "rc": 2, "cr": 2, "snapshot": 3,
                    "": 4, "final": 4, "release": 4, "sp": 5}.get(p.lower(), 4)
            key.append((0, rank, p.lower()))
    return key

def main():
    selected = {}          # (g,a) -> version
    all_requested = set()  # 所有被请求过的版本（Gradle 连冲突落败版本的元数据也要）
    queue = list(ROOTS)
    # extra-deps.txt: 构建报错后人工补充的坐标，一行一个 g:a:v
    extra_file = os.path.join(os.path.dirname(os.path.abspath(__file__)), "extra-deps.txt")
    if os.path.exists(extra_file):
        for line in open(extra_file):
            line = line.strip()
            if line and not line.startswith("#"):
                g, a, v = line.split(":")
                queue.append((g, a, v))
    classifier_jobs = list(CLASSIFIER_ROOTS)
    processed = set()      # (g,a,v) 已展开依赖
    failures = []

    while queue:
        g, a, v = queue.pop(0)
        if v.startswith("[") and v.endswith("]") and "," not in v:
            v = v[1:-1]  # [1.7.0] 表示精确版本
        elif v.startswith("[") or v.startswith("("):
            print(f"RANGE version skipped: {g}:{a}:{v}", file=sys.stderr)
            continue
        all_requested.add((g, a, v))
        current = selected.get((g, a))
        if current is None or version_key(v) > version_key(current):
            selected[(g, a)] = v
        else:
            v = current
        if (g, a, v) in processed:
            continue
        processed.add((g, a, v))
        _, _, deps, packaging = pom_model(g, a, v)
        for dg, da, dv, dtype, classifier in deps:
            if classifier:
                classifier_jobs.append((dg, da, dv, classifier))
            queue.append((dg, da, dv))

    print(f"resolved {len(selected)} artifacts")
    # 下载全部选定版本的 pom + 主文件
    jobs = []
    for (g, a, v) in sorted(all_requested):
        root = load_pom(g, a, v)
        packaging = "jar"
        if root is not None:
            packaging = text(root, "packaging") or "jar"
        jobs.append((g, a, v, f"{a}-{v}.pom"))
        if packaging in ("jar", "aar", "bundle"):
            ext = "aar" if packaging == "aar" else "jar"
            jobs.append((g, a, v, f"{a}-{v}.{ext}"))
    for (g, a), v in sorted(selected.items()):
        root = load_pom(g, a, v)
        packaging = "jar"
        if root is not None:
            packaging = text(root, "packaging") or "jar"
        jobs.append((g, a, v, f"{a}-{v}.pom"))
        if packaging in ("jar", "aar", "bundle"):
            ext = "aar" if packaging == "aar" else "jar"
            jobs.append((g, a, v, f"{a}-{v}.{ext}"))
    for g, a, v, classifier in classifier_jobs:
        jobs.append((g, a, v, f"{a}-{v}.pom"))
        jobs.append((g, a, v, f"{a}-{v}-{classifier}.jar"))

    # 去重
    jobs = sorted(set(jobs))
    print(f"downloading {len(jobs)} files...")
    def run(job):
        g, a, v, filename = job
        ok = download(g, a, v, filename)
        return (job, ok)
    done = 0
    with ThreadPoolExecutor(max_workers=8) as pool:
        for job, ok in pool.map(run, jobs):
            done += 1
            if not ok:
                failures.append(job)
            if done % 100 == 0:
                print(f"  {done}/{len(jobs)}")
    print(f"done. failures={len(failures)}")
    for f in failures:
        print("FAIL", f)

if __name__ == "__main__":
    main()
