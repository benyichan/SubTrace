// Generates BrandIcons.kt from simple-icons (latest + v11.14.0 merged).
// Services without a Simple Icons glyph get an accurate brand-color letter block.
const fs = require('fs');
const path = require('path');

function loadIcons(dir) {
  const si = require(path.join(dir, 'node_modules', 'simple-icons'));
  const bySlug = {};
  for (const v of Object.values(si)) if (v && v.slug) bySlug[v.slug] = v;
  return bySlug;
}
const latest = loadIcons(path.join(__dirname));
const old = loadIcons(path.join(__dirname, 'old'));
const icons = Object.assign({}, old, latest); // latest wins

// [id, displayName, aliases, slug|null, fallbackBg|null, fallbackText|null, fallbackFg|null]
const S = [
  // 视频
  ['netflix','Netflix',['netflix','奈飞','网飞'],'netflix'],
  ['disneyplus','Disney+',['disney','disney+','迪士尼'],null,'113CCF','D+'],
  ['max','Max',['max','hbo','hbomax'],'max'],
  ['hulu','Hulu',['hulu'],null,'1CE783','hulu','000000'],
  ['peacock','Peacock',['peacock'],null,'000000','P'],
  ['paramountplus','Paramount+',['paramount','paramount+'],'paramountplus'],
  ['crunchyroll','Crunchyroll',['crunchyroll'],'crunchyroll'],
  ['amazonprime','Amazon Prime',['prime','prime video','亚马逊会员'],'amazonprime'],
  ['appletv','Apple TV+',['apple tv','appletv','apple tv+'],'appletv'],
  ['youtube','YouTube Premium',['youtube','youtube premium','油管','yt会员'],'youtube'],
  ['youtubemusic','YouTube Music',['youtube music','ytm'],'youtubemusic'],
  ['twitch','Twitch',['twitch'],'twitch'],
  ['vimeo','Vimeo',['vimeo'],'vimeo'],
  ['bilibili','哔哩哔哩',['bilibili','b站','哔哩哔哩','bili'],'bilibili'],
  ['iqiyi','爱奇艺',['iqiyi','爱奇艺'],null,'00BE06','奇'],
  ['tencentvideo','腾讯视频',['tencent video','腾讯视频'],null,'FF6A00','腾'],
  ['youku','优酷',['youku','优酷'],null,'00A6FB','优'],
  ['douyin','抖音',['douyin','抖音','tiktok中国'],null,'161823','抖'],
  ['kuaishou','快手',['kuaishou','快手'],'kuaishou'],
  // 音乐
  ['spotify','Spotify',['spotify','声田'],'spotify'],
  ['applemusic','Apple Music',['apple music','苹果音乐'],'applemusic'],
  ['neteasecloudmusic','网易云音乐',['网易云','netease','网易云音乐','云音乐'],'neteasecloudmusic'],
  ['qqmusic','QQ音乐',['qq音乐','qqmusic','qq music'],null,'31C27C','Q'],
  ['tidal','TIDAL',['tidal'],'tidal'],
  ['deezer','Deezer',['deezer'],'deezer'],
  ['soundcloud','SoundCloud',['soundcloud'],'soundcloud'],
  ['audible','Audible',['audible','有声书'],'audible'],
  ['kindle','Kindle Unlimited',['kindle','kindle unlimited'],null,'FF9900','K'],
  ['wechatreading','微信读书',['微信读书','weread'],null,'2E7CF6','读'],
  // 云存储与办公
  ['icloud','iCloud+',['icloud','icloud+'],'icloud'],
  ['googleone','Google One',['google one','谷歌云'],null,'4285F4','One'],
  ['googledrive','Google Drive',['google drive','谷歌云盘'],'googledrive'],
  ['googlephotos','Google Photos',['google photos','谷歌相册'],'googlephotos'],
  ['dropbox','Dropbox',['dropbox'],'dropbox'],
  ['onedrive','OneDrive',['onedrive'],null,'0364B8','O'],
  ['box','Box',['box'],'box'],
  ['mega','MEGA',['mega'],'mega'],
  ['microsoft365','Microsoft 365',['microsoft 365','office 365','office','微软365','m365'],null,'D83B01','365'],
  ['notion','Notion',['notion'],'notion'],
  ['evernote','Evernote',['evernote','印象笔记'],'evernote'],
  ['todoist','Todoist',['todoist'],'todoist'],
  ['trello','Trello',['trello'],'trello'],
  ['asana','Asana',['asana'],'asana'],
  ['airtable','Airtable',['airtable'],'airtable'],
  ['miro','Miro',['miro'],'miro'],
  ['wps','WPS会员',['wps','wps会员','金山文档'],null,'E60012','W'],
  // AI
  ['chatgpt','ChatGPT',['chatgpt','openai','gpt'],'openai'],
  ['claude','Claude',['claude','anthropic'],'claude'],
  ['perplexity','Perplexity',['perplexity'],'perplexity'],
  ['midjourney','Midjourney',['midjourney','mj'],null,'000000','MJ'],
  ['runway','Runway',['runway'],null,'000000','R'],
  ['elevenlabs','ElevenLabs',['elevenlabs'],'elevenlabs'],
  ['cursor','Cursor',['cursor'],'cursor'],
  ['huggingface','Hugging Face',['huggingface','hugging face'],'huggingface'],
  ['replit','Replit',['replit'],'replit'],
  // 设计与开发
  ['adobecc','Adobe Creative Cloud',['adobe','creative cloud','adobe cc','ps','photoshop'],'adobecreativecloud'],
  ['figma','Figma',['figma'],'figma'],
  ['canva','Canva',['canva','可画'],'canva'],
  ['sketch','Sketch',['sketch'],'sketch'],
  ['github','GitHub',['github','gh'],'github'],
  ['gitlab','GitLab',['gitlab'],'gitlab'],
  ['jetbrains','JetBrains',['jetbrains','idea','webstorm','pycharm'],'jetbrains'],
  ['docker','Docker',['docker'],'docker'],
  ['vercel','Vercel',['vercel'],'vercel'],
  ['netlify','Netlify',['netlify'],'netlify'],
  ['cloudflare','Cloudflare',['cloudflare'],'cloudflare'],
  ['digitalocean','DigitalOcean',['digitalocean'],'digitalocean'],
  ['vultr','Vultr',['vultr'],'vultr'],
  // 安全与工具
  ['1password','1Password',['1password'],'1password'],
  ['bitwarden','Bitwarden',['bitwarden'],'bitwarden'],
  ['lastpass','LastPass',['lastpass'],'lastpass'],
  ['dashlane','Dashlane',['dashlane'],'dashlane'],
  ['nordvpn','NordVPN',['nordvpn','nord'],'nordvpn'],
  ['expressvpn','ExpressVPN',['expressvpn'],'expressvpn'],
  ['surfshark','Surfshark',['surfshark'],'surfshark'],
  ['proton','Proton',['proton','protonmail','protonvpn'],'protonmail'],
  ['grammarly','Grammarly',['grammarly'],'grammarly'],
  // 社交与通讯
  ['discord','Discord',['discord','nitro'],'discord'],
  ['telegram','Telegram Premium',['telegram','tg','电报'],'telegram'],
  ['x','X Premium',['x','twitter','推特'],'x'],
  ['linkedin','LinkedIn Premium',['linkedin','领英'],'linkedin'],
  ['zoom','Zoom',['zoom'],'zoom'],
  ['slack','Slack',['slack'],'slack'],
  ['whatsapp','WhatsApp',['whatsapp'],'whatsapp'],
  ['instagram','Instagram',['instagram','ig','ins'],'instagram'],
  ['facebook','Facebook',['facebook','fb','meta'],'facebook'],
  ['tiktok','TikTok',['tiktok'],'tiktok'],
  ['snapchat','Snapchat',['snapchat'],'snapchat'],
  ['pinterest','Pinterest',['pinterest'],'pinterest'],
  ['reddit','Reddit Premium',['reddit'],'reddit'],
  ['wechat','微信',['wechat','微信'],'wechat'],
  ['qq','QQ',['qq','腾讯qq'],'qq'],
  ['sinaweibo','微博',['weibo','微博','新浪微博'],null,'E6162D','微'],
  ['zhihu','知乎盐选',['zhihu','知乎','盐选'],'zhihu'],
  ['xiaohongshu','小红书',['xiaohongshu','小红书','red'],'xiaohongshu'],
  ['douban','豆瓣',['douban','豆瓣'],'douban'],
  ['baidu','百度网盘',['baidu','百度','百度网盘'],'baidu'],
  // 游戏
  ['playstation','PlayStation Plus',['playstation','ps','psn','ps plus','索尼'],'playstation'],
  ['xbox','Xbox Game Pass',['xbox','game pass','xgp','微软游戏'],'xbox'],
  ['nintendoswitch','Nintendo Switch Online',['nintendo','switch','任天堂','ns会员'],'nintendoswitch'],
  ['steam','Steam',['steam'],'steam'],
  ['epicgames','Epic Games',['epic','epic games'],'epicgames'],
  ['roblox','Roblox',['roblox'],'roblox'],
  ['ea','EA Play',['ea','ea play'],'ea'],
  ['ubisoft','Ubisoft+',['ubisoft','育碧'],'ubisoft'],
  ['battledotnet','Battle.net',['battle.net','暴雪','战网'],'battledotnet'],
  ['gog','GOG',['gog'],'gogdotcom'],
  ['itchio','itch.io',['itch.io','itchio'],'itchdotio'],
  // 学习与资讯
  ['duolingo','Duolingo',['duolingo','多邻国'],'duolingo'],
  ['coursera','Coursera',['coursera'],'coursera'],
  ['udemy','Udemy',['udemy'],'udemy'],
  ['edx','edX',['edx'],'edx'],
  ['khanacademy','Khan Academy',['khan academy','可汗学院'],'khanacademy'],
  ['skillshare','Skillshare',['skillshare'],'skillshare'],
  ['masterclass','MasterClass',['masterclass'],null,'000000','MC'],
  ['blinkist','Blinkist',['blinkist'],null,'2CE080','B','000000'],
  ['headspace','Headspace',['headspace'],'headspace'],
  ['calm','Calm',['calm'],null,'2E5A88','C'],
  ['medium','Medium',['medium'],'medium'],
  ['substack','Substack',['substack'],'substack'],
  ['patreon','Patreon',['patreon'],'patreon'],
  ['nytimes','The New York Times',['nytimes','纽约时报','nyt'],null,'000000','NYT'],
  ['theguardian','The Guardian',['guardian','卫报'],'theguardian'],
  ['bloomberg','Bloomberg',['bloomberg','彭博'],null,'2800D7','B'],
  ['economist','The Economist',['economist','经济学人'],null,'E3120B','E'],
  ['wikipedia','Wikipedia',['wikipedia','维基百科'],'wikipedia'],
  // 生活与购物
  ['taobao','淘宝88VIP',['taobao','淘宝','88vip','88会员'],'taobao'],
  ['tmall','天猫',['tmall','天猫'],null,'FF0036','猫'],
  ['jd','京东PLUS',['jd','京东','京东plus','plus会员'],null,'E1251B','JD'],
  ['pinduoduo','拼多多',['pinduoduo','拼多多','pdd'],null,'E02E24','拼'],
  ['meituan','美团',['meituan','美团'],'meituan'],
  ['eleme','饿了么',['eleme','饿了么'],null,'0097FF','饿'],
  ['alipay','支付宝',['alipay','支付宝'],'alipay'],
  ['amazon','Amazon',['amazon','亚马逊'],'amazon'],
  ['ebay','eBay',['ebay'],'ebay'],
  ['etsy','Etsy',['etsy'],'etsy'],
  ['shopify','Shopify',['shopify'],'shopify'],
  ['paypal','PayPal',['paypal'],'paypal'],
  ['airbnb','Airbnb',['airbnb','爱彼迎'],'airbnb'],
  ['booking','Booking.com',['booking','booking.com','缤客'],'bookingdotcom'],
  ['uber','Uber',['uber','优步'],'uber'],
  ['strava','Strava',['strava'],'strava'],
  ['fitbit','Fitbit Premium',['fitbit'],'fitbit'],
  ['nike','Nike',['nike','耐克'],'nike'],
  ['apple','Apple',['apple','苹果'],'apple'],
  ['google','Google',['google','谷歌'],'google'],
  ['microsoft','Microsoft',['microsoft','微软'],'microsoft'],
  ['samsung','Samsung',['samsung','三星'],'samsung'],
  ['huawei','华为',['huawei','华为'],'huawei'],
  ['xiaomi','小米',['xiaomi','小米'],'xiaomi'],
  ['alibaba','阿里云',['alibaba','阿里','阿里云','aliyun'],null,'FF6A00','阿'],
  ['tencent','腾讯',['tencent','腾讯'],null,'0052D9','腾'],
  ['netease','网易',['netease','网易'],null,'D43C33','网'],
];

function esc(s) { return s.replace(/\\/g, '\\\\').replace(/"/g, '\\"').replace(/\$/g, '\\$'); }

let out = `package cn.benyi.subscriptionmanager.icons

// 品牌图标库：图形路径来自 Simple Icons（CC0），构建时由 tools-gen/generate-icons.js 生成。
// 没有官方图形的品牌使用准确品牌色 + 白色简称字块兜底（path 为 null）。

data class BrandIcon(
    val id: String,
    val name: String,
    val aliases: List<String>,
    val hex: String,
    val path: String?,
    val fallbackText: String?,
    val fallbackFg: String?
)

object BrandIcons {
    val all: List<BrandIcon> = listOf(
`;

let withPath = 0, fallback = 0;
const fallbackNames = [];
for (const [id, name, aliases, slug, fbBg, fbText, fbFg] of S) {
  const icon = slug ? icons[slug] : null;
  if (slug && !icon) { console.error('WARN slug not found:', slug, id); }
  const aliasStr = aliases.map(a => `"${esc(a)}"`).join(', ');
  if (icon) {
    withPath++;
    out += `        BrandIcon("${id}", "${esc(name)}", listOf(${aliasStr}), "${icon.hex}", "${esc(icon.path)}", null, null),\n`;
  } else {
    fallback++;
    fallbackNames.push(name);
    out += `        BrandIcon("${id}", "${esc(name)}", listOf(${aliasStr}), "${fbBg}", null, "${esc(fbText)}", ${fbFg ? `"${fbFg}"` : 'null'}),\n`;
  }
}
out += `    )

    private val byId: Map<String, BrandIcon> = all.associateBy { it.id }

    fun byId(id: String?): BrandIcon? = id?.let { byId[it] }

    private fun norm(s: String): String =
        s.lowercase().replace(Regex("[\\\\s\\\\-_·・]"), "")

    /** 按订阅名称自动匹配品牌图标，中英文别名均可。 */
    fun match(query: String): BrandIcon? {
        val q = norm(query)
        if (q.isEmpty()) return null
        var best: BrandIcon? = null
        var bestScore = 0
        for (icon in all) {
            val candidates = listOf(icon.name, icon.id) + icon.aliases
            for (c in candidates) {
                val n = norm(c)
                if (n.isEmpty()) continue
                val score = when {
                    n == q -> 100
                    q.contains(n) -> 60 + n.length
                    n.contains(q) && q.length >= 2 -> 40 + q.length
                    else -> 0
                }
                if (score > bestScore) { bestScore = score; best = icon }
            }
        }
        return if (bestScore >= 40) best else null
    }

    fun search(query: String): List<BrandIcon> {
        val q = norm(query)
        if (q.isEmpty()) return all
        return all.filter { icon ->
            (listOf(icon.name, icon.id) + icon.aliases).any { norm(it).contains(q) }
        }
    }
}
`;

const dest = path.join(__dirname, '..', 'app', 'src', 'main', 'java', 'cn', 'benyi', 'subscriptionmanager', 'icons', 'BrandIcons.kt');
fs.mkdirSync(path.dirname(dest), { recursive: true });
fs.writeFileSync(dest, out);
console.log(`total=${S.length} withPath=${withPath} fallback=${fallback}`);
console.log('fallback:', fallbackNames.join('、'));
console.log('bytes:', Buffer.byteLength(out));
