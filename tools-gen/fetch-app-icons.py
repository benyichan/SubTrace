#!/usr/bin/env python3
"""构建时批量抓取 App Store 真实图标（iTunes Search API），缓存到工程目录，
缩放转码为 256px WebP 存入 App assets，并生成 Kotlin 索引 AppIcons.kt。
完全离线运行于 App 内：图标在构建时嵌入，不依赖运行时网络。
"""
import json, os, re, sys, time, urllib.parse, urllib.request
from io import BytesIO
from PIL import Image

ROOT = os.path.dirname(os.path.abspath(__file__))
CACHE_DIR = os.path.join(ROOT, "icon-cache")
CACHE_JSON = os.path.join(ROOT, "icon-cache.json")
ASSETS_DIR = os.path.join(ROOT, "..", "app", "src", "main", "assets", "appicons")
KOTLIN_OUT = os.path.join(
    ROOT, "..", "app", "src", "main", "java", "com", "benyi",
    "subtrace", "icons", "AppIcons.kt")

os.makedirs(CACHE_DIR, exist_ok=True)
os.makedirs(ASSETS_DIR, exist_ok=True)

# id, 搜索词, 别名, 国家顺序, 接受关键词(小写, trackName 或 artistName 命中任一)
# 国家: cn 优先拿中文名；不在国区的服务 us 优先。
SERVICES = [
    ("netflix", "Netflix", ["netflix", "奈飞", "网飞"], ["us", "cn"], ["netflix"]),
    ("spotify", "Spotify", ["spotify", "声田"], ["us", "cn"], ["spotify"]),
    ("youtube", "YouTube", ["youtube", "youtube premium", "油管"], ["us", "cn"], ["youtube"]),
    ("youtubemusic", "YouTube Music", ["youtube music"], ["us", "cn"], ["youtube music"]),
    ("disneyplus", "Disney+", ["disney+", "disney", "迪士尼"], ["us", "cn"], ["disney"]),
    ("max", "Max", ["max", "hbo"], ["us"], ["max"]),
    ("hulu", "Hulu", ["hulu"], ["us"], ["hulu"]),
    ("peacock", "Peacock TV", ["peacock"], ["us"], ["peacock"]),
    ("paramountplus", "Paramount+", ["paramount+", "paramount"], ["us"], ["paramount"]),
    ("crunchyroll", "Crunchyroll", ["crunchyroll"], ["us", "cn"], ["crunchyroll"]),
    ("amazonprime", "Amazon Prime Video", ["prime video", "amazon prime", "亚马逊会员"], ["us", "cn"], ["prime video"]),
    ("appletv", "Apple TV", ["apple tv", "apple tv+"], ["cn", "us"], ["apple tv"]),
    ("applemusic", "Apple Music", ["apple music", "苹果音乐"], ["cn", "us"], ["apple music", "音乐"]),
    ("twitch", "Twitch", ["twitch"], ["us", "cn"], ["twitch"]),
    ("vimeo", "Vimeo", ["vimeo"], ["us", "cn"], ["vimeo"]),
    ("bilibili", "哔哩哔哩", ["bilibili", "b站", "哔哩哔哩"], ["cn", "us"], ["哔哩哔哩", "bilibili"]),
    ("iqiyi", "爱奇艺", ["iqiyi", "爱奇艺"], ["cn", "us"], ["爱奇艺", "iqiyi"]),
    ("tencentvideo", "腾讯视频", ["tencent video", "腾讯视频"], ["cn", "us"], ["腾讯视频"]),
    ("youku", "优酷", ["youku", "优酷"], ["cn", "us"], ["优酷", "youku"]),
    ("douyin", "抖音", ["douyin", "抖音"], ["cn"], ["抖音"]),
    ("kuaishou", "快手", ["kuaishou", "快手"], ["cn"], ["快手"]),
    ("neteasecloudmusic", "网易云音乐", ["网易云", "网易云音乐", "云音乐"], ["cn", "us"], ["网易云音乐"]),
    ("qqmusic", "QQ音乐", ["qq音乐", "qqmusic"], ["cn", "us"], ["qq音乐"]),
    ("tidal", "TIDAL", ["tidal"], ["us", "cn"], ["tidal"]),
    ("deezer", "Deezer", ["deezer"], ["us", "cn"], ["deezer"]),
    ("soundcloud", "SoundCloud", ["soundcloud"], ["us", "cn"], ["soundcloud"]),
    ("audible", "Audible", ["audible"], ["us", "cn"], ["audible"]),
    ("kindle", "Kindle", ["kindle"], ["cn", "us"], ["kindle"]),
    ("wechatreading", "微信读书", ["微信读书", "weread"], ["cn", "us"], ["微信读书"]),
    ("googleone", "Google One", ["google one"], ["us", "cn"], ["google one"]),
    ("googledrive", "Google Drive", ["google drive", "谷歌云盘"], ["cn", "us"], ["google drive", "云端硬盘"]),
    ("googlephotos", "Google Photos", ["google photos", "谷歌相册"], ["cn", "us"], ["google photos", "相册"]),
    ("dropbox", "Dropbox", ["dropbox"], ["cn", "us"], ["dropbox"]),
    ("onedrive", "Microsoft OneDrive", ["onedrive"], ["cn", "us"], ["onedrive"]),
    ("box", "Box", ["box"], ["us", "cn"], ["box"]),
    ("mega", "MEGA", ["mega"], ["us", "cn"], ["mega"]),
    ("microsoft365", "Microsoft 365 Copilot", ["microsoft 365", "office 365", "office", "m365"], ["cn", "us"], ["microsoft 365"]),
    ("notion", "Notion", ["notion"], ["cn", "us"], ["notion"]),
    ("obsidian", "Obsidian", ["obsidian", "黑曜石"], ["cn", "us"], ["obsidian"]),
    ("evernote", "印象笔记", ["evernote", "印象笔记"], ["cn", "us"], ["印象笔记", "evernote"]),
    ("todoist", "Todoist", ["todoist"], ["cn", "us"], ["todoist"]),
    ("trello", "Trello", ["trello"], ["cn", "us"], ["trello"]),
    ("asana", "Asana", ["asana"], ["cn", "us"], ["asana"]),
    ("airtable", "Airtable", ["airtable"], ["cn", "us"], ["airtable"]),
    ("miro", "Miro", ["miro"], ["cn", "us"], ["miro"]),
    ("wps", "WPS Office", ["wps", "wps会员"], ["cn", "us"], ["wps"]),
    ("dingtalk", "钉钉", ["dingtalk", "钉钉"], ["cn", "us"], ["钉钉", "dingtalk"]),
    ("feishu", "飞书", ["feishu", "飞书", "lark"], ["cn", "us"], ["飞书", "lark"]),
    ("chatgpt", "ChatGPT", ["chatgpt", "openai", "gpt"], ["us", "cn"], ["chatgpt"]),
    ("claude", "Claude", ["claude", "anthropic"], ["us", "cn"], ["claude"]),
    ("perplexity", "Perplexity", ["perplexity"], ["us", "cn"], ["perplexity"]),
    ("runway", "Runway", ["runway"], ["us", "cn"], ["runway"]),
    ("elevenlabs", "ElevenLabs", ["elevenlabs"], ["us", "cn"], ["elevenlabs"]),
    ("huggingface", "Hugging Face", ["huggingface", "hugging face"], ["us", "cn"], ["hugging"]),
    ("replit", "Replit", ["replit"], ["us", "cn"], ["replit"]),
    ("adobecc", "Photoshop Express", ["adobe", "creative cloud", "lightroom", "photoshop"], ["cn", "us"], ["photoshop", "lightroom"]),
    ("figma", "Figma", ["figma"], ["cn", "us"], ["figma"]),
    ("canva", "Canva", ["canva", "可画"], ["cn", "us"], ["canva", "可画"]),
    ("sketch", "Sketch", ["sketch"], ["us", "cn"], ["sketch"]),
    ("github", "GitHub", ["github"], ["cn", "us"], ["github"]),
    ("gitlab", "GitLab", ["gitlab"], ["cn", "us"], ["gitlab"]),
    ("vercel", "Vercel", ["vercel"], ["us", "cn"], ["vercel"]),
    ("cloudflare", "Cloudflare", ["cloudflare"], ["cn", "us"], ["cloudflare"]),
    ("digitalocean", "DigitalOcean", ["digitalocean"], ["us", "cn"], ["digitalocean"]),
    ("1password", "1Password", ["1password"], ["cn", "us"], ["1password"]),
    ("bitwarden", "Bitwarden", ["bitwarden"], ["cn", "us"], ["bitwarden"]),
    ("lastpass", "LastPass", ["lastpass"], ["cn", "us"], ["lastpass"]),
    ("dashlane", "Dashlane", ["dashlane"], ["cn", "us"], ["dashlane"]),
    ("nordvpn", "NordVPN", ["nordvpn"], ["us", "cn"], ["nordvpn"]),
    ("expressvpn", "ExpressVPN", ["expressvpn"], ["us", "cn"], ["expressvpn"]),
    ("surfshark", "Surfshark", ["surfshark"], ["us", "cn"], ["surfshark"]),
    ("proton", "Proton VPN", ["proton", "protonvpn", "protonmail"], ["us", "cn"], ["proton"]),
    ("grammarly", "Grammarly", ["grammarly"], ["cn", "us"], ["grammarly"]),
    ("discord", "Discord", ["discord", "nitro"], ["us", "cn"], ["discord"]),
    ("telegram", "Telegram", ["telegram", "tg", "电报"], ["cn", "us"], ["telegram"]),
    ("x", "X", ["x", "twitter", "推特"], ["us", "cn"], ["x corp", "twitter"]),
    ("linkedin", "LinkedIn", ["linkedin", "领英"], ["cn", "us"], ["linkedin", "领英"]),
    ("zoom", "Zoom", ["zoom"], ["cn", "us"], ["zoom"]),
    ("slack", "Slack", ["slack"], ["cn", "us"], ["slack"]),
    ("whatsapp", "WhatsApp", ["whatsapp"], ["cn", "us"], ["whatsapp"]),
    ("instagram", "Instagram", ["instagram", "ig"], ["us", "cn"], ["instagram"]),
    ("facebook", "Facebook", ["facebook", "fb"], ["us", "cn"], ["facebook"]),
    ("tiktok", "TikTok", ["tiktok"], ["us", "cn"], ["tiktok"]),
    ("snapchat", "Snapchat", ["snapchat"], ["us", "cn"], ["snapchat"]),
    ("pinterest", "Pinterest", ["pinterest"], ["us", "cn"], ["pinterest"]),
    ("reddit", "Reddit", ["reddit"], ["us", "cn"], ["reddit"]),
    ("wechat", "微信", ["wechat", "微信"], ["cn", "us"], ["微信", "wechat"]),
    ("qq", "QQ", ["qq"], ["cn", "us"], ["qq"]),
    ("sinaweibo", "微博", ["weibo", "微博"], ["cn", "us"], ["微博"]),
    ("zhihu", "知乎", ["zhihu", "知乎", "盐选"], ["cn", "us"], ["知乎"]),
    ("xiaohongshu", "小红书", ["xiaohongshu", "小红书"], ["cn", "us"], ["小红书"]),
    ("douban", "豆瓣", ["douban", "豆瓣"], ["cn", "us"], ["豆瓣"]),
    ("baidu", "百度网盘", ["baidu", "百度网盘", "百度"], ["cn", "us"], ["百度网盘"]),
    ("playstation", "PlayStation App", ["playstation", "psn", "ps plus"], ["us", "cn"], ["playstation"]),
    ("xbox", "Xbox", ["xbox", "game pass", "xgp"], ["us", "cn"], ["xbox"]),
    ("nintendoswitch", "Nintendo Switch Online", ["nintendo", "switch", "任天堂"], ["us", "cn"], ["nintendo switch"]),
    ("steam", "Steam", ["steam"], ["us", "cn"], ["steam"]),
    ("epicgames", "Epic Games", ["epic games", "epic"], ["us", "cn"], ["epic"]),
    ("roblox", "Roblox", ["roblox"], ["us", "cn"], ["roblox"]),
    ("ea", "EA", ["ea play", "ea"], ["us", "cn"], ["ea"]),
    ("duolingo", "Duolingo", ["duolingo", "多邻国"], ["cn", "us"], ["duolingo", "多邻国"]),
    ("coursera", "Coursera", ["coursera"], ["cn", "us"], ["coursera"]),
    ("udemy", "Udemy", ["udemy"], ["cn", "us"], ["udemy"]),
    ("khanacademy", "Khan Academy", ["khan academy", "可汗学院"], ["cn", "us"], ["khan"]),
    ("skillshare", "Skillshare", ["skillshare"], ["us", "cn"], ["skillshare"]),
    ("masterclass", "MasterClass", ["masterclass"], ["us", "cn"], ["masterclass"]),
    ("blinkist", "Blinkist", ["blinkist"], ["us", "cn"], ["blinkist"]),
    ("headspace", "Headspace", ["headspace"], ["cn", "us"], ["headspace"]),
    ("calm", "Calm", ["calm"], ["cn", "us"], ["calm"]),
    ("medium", "Medium", ["medium"], ["cn", "us"], ["medium"]),
    ("substack", "Substack", ["substack"], ["us", "cn"], ["substack"]),
    ("patreon", "Patreon", ["patreon"], ["us", "cn"], ["patreon"]),
    ("nytimes", "NYTimes", ["nytimes", "纽约时报", "nyt"], ["us", "cn"], ["nytimes", "new york times"]),
    ("theguardian", "The Guardian", ["guardian", "卫报"], ["us", "cn"], ["guardian"]),
    ("bloomberg", "Bloomberg", ["bloomberg", "彭博"], ["us", "cn"], ["bloomberg"]),
    ("economist", "The Economist", ["economist", "经济学人"], ["us", "cn"], ["economist"]),
    ("wikipedia", "Wikipedia", ["wikipedia", "维基百科"], ["cn", "us"], ["wikipedia", "维基"]),
    ("taobao", "淘宝", ["taobao", "淘宝", "88vip"], ["cn", "us"], ["淘宝"]),
    ("tmall", "天猫", ["tmall", "天猫"], ["cn", "us"], ["天猫"]),
    ("jd", "京东", ["jd", "京东", "京东plus"], ["cn", "us"], ["京东"]),
    ("pinduoduo", "拼多多", ["pinduoduo", "拼多多", "pdd"], ["cn", "us"], ["拼多多"]),
    ("meituan", "美团", ["meituan", "美团"], ["cn", "us"], ["美团"]),
    ("eleme", "淘宝闪购", ["eleme", "饿了么", "淘宝闪购"], ["cn", "us"], ["饿了么", "淘宝闪购"]),
    ("alipay", "支付宝", ["alipay", "支付宝"], ["cn", "us"], ["支付宝"]),
    ("amazon", "Amazon", ["amazon", "亚马逊"], ["cn", "us"], ["amazon", "亚马逊"]),
    ("ebay", "eBay", ["ebay"], ["cn", "us"], ["ebay"]),
    ("etsy", "Etsy", ["etsy"], ["us", "cn"], ["etsy"]),
    ("shopify", "Shopify", ["shopify"], ["cn", "us"], ["shopify"]),
    ("paypal", "PayPal", ["paypal"], ["cn", "us"], ["paypal"]),
    ("airbnb", "Airbnb", ["airbnb", "爱彼迎"], ["cn", "us"], ["airbnb", "爱彼迎"]),
    ("booking", "Booking.com", ["booking", "缤客"], ["cn", "us"], ["booking"]),
    ("uber", "Uber", ["uber", "优步"], ["us", "cn"], ["uber"]),
    ("strava", "Strava", ["strava"], ["cn", "us"], ["strava"]),
    ("fitbit", "Fitbit", ["fitbit"], ["cn", "us"], ["fitbit"]),
    ("nike", "Nike", ["nike", "耐克"], ["cn", "us"], ["nike", "耐克"]),
    ("amap", "高德地图", ["amap", "高德", "高德地图"], ["cn", "us"], ["高德"]),
    ("didi", "滴滴出行", ["didi", "滴滴"], ["cn", "us"], ["滴滴"]),
    ("aliyun", "阿里云", ["aliyun", "阿里云"], ["cn", "us"], ["阿里云"]),
    ("huawei", "华为云空间", ["huawei", "华为", "云空间"], ["cn", "us"], ["云空间", "华为"]),
    ("xiaomi", "小米商城", ["xiaomi", "小米"], ["cn", "us"], ["小米"]),
]

# 扩容清单（extra_services.py）：去重、去掉与主清单重复的填充项，封顶避免 APK 过大
try:
    from extra_services import EXTRA_SERVICES
    _main_ids = {s[0] for s in SERVICES}
    _seen = set(_main_ids)
    for _svc in EXTRA_SERVICES:
        _sid = _svc[0]
        if _sid in _seen:
            continue
        _base = re.sub(r"\d+$", "", _sid)
        if _base != _sid and _base in _main_ids:
            continue
        _seen.add(_sid)
        SERVICES.append(_svc)
    SERVICES = SERVICES[:700]
except ImportError:
    pass

opener = urllib.request.build_opener(urllib.request.ProxyHandler())
HEADERS = {"User-Agent": "Mozilla/5.0 (subscription-manager icon fetch)"}

def http_get(url, binary=False):
    req = urllib.request.Request(url, headers=HEADERS)
    with opener.open(req, timeout=30) as resp:
        data = resp.read()
    return data if binary else data.decode("utf-8", "replace")

def search(country, term):
    q = urllib.parse.urlencode({"term": term, "entity": "software", "limit": 10})
    url = f"https://itunes.apple.com/{country}/search?{q}"
    for attempt in range(3):
        try:
            return json.loads(http_get(url)).get("results", [])
        except Exception as e:
            print(f"  retry {country} {term}: {e}", file=sys.stderr)
            time.sleep(2 * (attempt + 1))
    return []

REJECT = ["商家版", "特价版", "精灵", "车主", "概念", "简洁版", "admin", "business",
          "inbox", "events", "tracker", "widgets", "homepage", "recruiter", "studio",
          "remote", "manager", "facer", "delivery", "watchsapp", "b-unit", "on call",
          "emm", "connect", "pro card", "a to z", "fashion",
          "voyance", "guardians", "streiv", "channel hub", "summary for", "link",
          "司机", "商家", "极速版", "青春版", "怀旧版", " chat", "rooms", "sales navigator"]

# 这些服务必须官方开发者，避免同名山寨 App
ARTIST_MUST = {
    "zoom": ["zoom"], "whatsapp": ["whatsapp"], "telegram": ["telegram"],
    "slack": ["slack"], "canva": ["canva"], "cloudflare": ["cloudflare"],
    "vercel": ["vercel"], "digitalocean": ["digitalocean"],
    "huggingface": ["hugging"], "replit": ["replit"], "runway": ["runway"],
    "headspace": ["headspace"], "miro": ["realtimeboard", "miro"], "asana": ["asana"],
    "github": ["github"], "gitlab": ["gitlab"], "mega": ["mega limited"],
    "kindle": ["amzn", "amazon"], "linkedin": ["linkedin"], "microsoft365": ["microsoft"],
    "dropbox": ["dropbox"], "shopify": ["shopify"], "booking": ["booking"],
    "uber": ["uber"], "paypal": ["paypal"], "amazon": ["amzn", "amazon"],
    "appletv": ["apple"], "steam": ["valve"], "ea": ["electronic arts"],
    "max": ["warner", "hbo"], "medium": ["medium", "a medium"],
    "theguardian": ["guardian"], "bloomberg": ["bloomberg"],
    "strava": ["strava"], "fitbit": ["fitbit", "google"],
    "sketch": ["sketch b.v"], "masterclass": ["masterclass"],
    "notion": ["notion"], "adobecc": ["adobe"],
}

def pick(results, accept, term, sid=None):
    """选最匹配结果：拒绝山寨/子产品，官方开发者与精确名称优先。"""
    best, best_score = None, -1
    for r in results:
        name = (r.get("trackName") or "")
        artist = (r.get("artistName") or "")
        nl, al = name.lower(), artist.lower()
        hay = nl + " " + al
        if any(x in nl for x in REJECT):
            continue
        if not any(a in hay for a in accept):
            continue
        if sid == "vercel" and "vercel" not in nl:
            continue
        must = ARTIST_MUST.get(sid or "")
        if must and not any(m in al for m in must):
            continue
        score = 0
        tl = term.lower()
        if nl == tl: score += 120
        if nl.startswith(tl): score += 60
        if tl in nl: score += 40
        if any(nl.startswith(a) for a in accept): score += 30
        if any(a in al for a in accept): score += 25
        score += max(0, 24 - len(name))
        if score > best_score:
            best, best_score = r, score
    return best

def process_one(args):
    sid, term, aliases, countries, accept, cache = args
    cached = cache.get(sid)
    asset_path = os.path.join(ASSETS_DIR, sid + ".webp")
    if cached and os.path.exists(asset_path):
        return ({**cached, "aliases": aliases}, None)
    found = None
    for country in countries:
        results = search(country, term)
        time.sleep(0.4)
        found = pick(results, accept, term, sid)
        if found:
            found["_country"] = country
            break
    if not found:
        return (None, sid)
    art = found.get("artworkUrl512") or found.get("artworkUrl100") or ""
    try:
        raw = http_get(art, binary=True)
        img = Image.open(BytesIO(raw)).convert("RGB")
        img = img.resize((256, 256), Image.LANCZOS)
        img.save(asset_path, "WEBP", quality=88)
    except Exception:
        return (None, sid)
    entry = {
        "id": sid,
        "name": found.get("trackName", term),
        "artist": found.get("artistName", ""),
        "country": found["_country"],
        "file": sid + ".webp",
        "aliases": aliases,
    }
    return (entry, None)

def main():
    cache = {}
    if os.path.exists(CACHE_JSON):
        cache = json.load(open(CACHE_JSON, encoding="utf-8"))
    entries, missing = [], []
    from concurrent.futures import ThreadPoolExecutor
    jobs = [(sid, term, aliases, countries, accept, cache)
            for sid, term, aliases, countries, accept in SERVICES]
    done = 0
    with ThreadPoolExecutor(max_workers=4) as pool:
        for entry, miss in pool.map(process_one, jobs):
            done += 1
            if entry:
                entries.append(entry)
                cache[entry["id"]] = {
                    k: entry[k] for k in ("id", "name", "artist", "country", "file")
                }
            if miss:
                missing.append(miss)
            if done % 50 == 0:
                print(f"progress {done}/{len(jobs)} ok={len(entries)} miss={len(missing)}",
                      flush=True)
                json.dump(cache, open(CACHE_JSON, "w", encoding="utf-8"),
                          ensure_ascii=False, indent=1)
    json.dump(cache, open(CACHE_JSON, "w", encoding="utf-8"),
              ensure_ascii=False, indent=1)

    def esc(s):
        return s.replace("\\", "\\\\").replace('"', '\\"').replace("$", "\\$")

    lines = [
        "package com.benyi.subtrace.icons",
        "",
        "// App Store 真实图标索引：构建时由 tools-gen/fetch-app-icons.py 通过",
        "// iTunes Search API 抓取并嵌入 assets/appicons/，运行时完全离线。",
        "",
        "data class AppIconEntry(",
        "    val id: String,",
        "    val name: String,",
        "    val aliases: List<String>,",
        "    val file: String",
        ")",
        "",
        "object AppIcons {",
        "    val all: List<AppIconEntry> = listOf(",
    ]
    for e in sorted(entries, key=lambda x: x["name"].lower()):
        alias_str = ", ".join(f'"{esc(a)}"' for a in e["aliases"])
        lines.append(
            f'        AppIconEntry("{e["id"]}", "{esc(e["name"])}", '
            f'listOf({alias_str}), "{e["file"]}"),')
    lines += [
        "    )",
        "",
        "    private val byId: Map<String, AppIconEntry> = all.associateBy { it.id }",
        "",
        "    fun byId(id: String?): AppIconEntry? = id?.let { byId[it] }",
        "",
        "    private fun norm(s: String): String =",
        '        s.lowercase().replace(Regex("[\\\\s\\\\-_·・]"), "")',
        "",
        "    fun match(query: String): AppIconEntry? {",
        "        val q = norm(query)",
        "        if (q.isEmpty()) return null",
        "        var best: AppIconEntry? = null",
        "        var bestScore = 0",
        "        for (entry in all) {",
        "            for (c in listOf(entry.name, entry.id) + entry.aliases) {",
        "                val n = norm(c)",
        "                if (n.isEmpty()) continue",
        "                val score = when {",
        "                    n == q -> 100",
        "                    q.contains(n) -> 60 + n.length",
        "                    n.contains(q) && q.length >= 2 -> 40 + q.length",
        "                    else -> 0",
        "                }",
        "                if (score > bestScore) { bestScore = score; best = entry }",
        "            }",
        "        }",
        "        return if (bestScore >= 40) best else null",
        "    }",
        "",
        "    fun search(query: String): List<AppIconEntry> {",
        "        val q = norm(query)",
        "        if (q.isEmpty()) return all",
        "        return all.filter { entry ->",
        "            (listOf(entry.name, entry.id) + entry.aliases).any { norm(it).contains(q) }",
        "        }",
        "    }",
        "}",
        "",
    ]
    os.makedirs(os.path.dirname(KOTLIN_OUT), exist_ok=True)
    open(KOTLIN_OUT, "w", encoding="utf-8").write("\n".join(lines))
    total_kb = sum(os.path.getsize(os.path.join(ASSETS_DIR, e["file"]))
                   for e in entries) // 1024
    print(f"\nDONE fetched={len(entries)} missing={len(missing)} "
          f"assets_total={total_kb}KB")
    print("missing:", ", ".join(missing))

if __name__ == "__main__":
    main()
