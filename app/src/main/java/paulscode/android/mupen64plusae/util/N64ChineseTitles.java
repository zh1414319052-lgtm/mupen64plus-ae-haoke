/*
 * Mupen64PlusAE, an N64 emulator for the Android platform
 *
 * Copyright (C) 2013 Paul Lamb
 *
 * This file is part of Mupen64PlusAE.
 *
 * Mupen64PlusAE is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version.
 */
package paulscode.android.mupen64plusae.util;

import android.content.Context;
import android.text.TextUtils;

import java.util.Locale;

/**
 * Offline Chinese title dictionary and alias search helper for classic Nintendo 64 games.
 */
public final class N64ChineseTitles {

    private static final class Entry {
        final String[] keys;
        final String zhTitle;
        final String aliases;

        Entry(String zhTitle, String aliases, String... keys) {
            this.zhTitle = zhTitle;
            this.aliases = aliases != null ? aliases.toLowerCase(Locale.ROOT) : "";
            this.keys = keys;
        }
    }

    // Ordered so more specific sequel/subtitle matches appear before shorter base prefixes.
    private static final Entry[] CATALOG = new Entry[] {
            // Mario & Luigi / Donkey Kong / Yoshi
            new Entry("超级马里奥64", "马力欧 马里奥64 sm64 mario64", "super mario 64"),
            new Entry("马里奥赛车64", "马车64 马力欧赛车 mk64", "mario kart 64"),
            new Entry("纸片马里奥", "马里奥故事 纸马 paper mario", "paper mario", "mario story"),
            new Entry("马里奥派对3", "马派3 马力欧派对3", "mario party 3"),
            new Entry("马里奥派对2", "马派2 马力欧派对2", "mario party 2"),
            new Entry("马里奥派对", "马派1 马力欧派对", "mario party"),
            new Entry("马里奥网球64", "马力欧网球", "mario tennis"),
            new Entry("马里奥高尔夫64", "马力欧高尔夫", "mario golf"),
            new Entry("马里奥医生64", "马力欧医生", "dr mario 64", "dr. mario 64"),
            new Entry("耀西故事", "耀西物语 约西", "yoshi s story", "yoshis story", "yoshi story"),
            new Entry("大金刚64", "森喜刚64 咚奇刚64 dk64", "donkey kong 64"),
            new Entry("迪迪金刚赛车", "迪迪赛车 dkr", "diddy kong racing"),

            // Legend of Zelda
            new Entry("塞尔达传说：姆吉拉的假面", "萨尔达 假面 魔吉拉 梅祖拉 mm", "majora s mask", "majoras mask", "zelda majora", "mujura"),
            new Entry("塞尔达传说：时之笛", "萨尔达 时光之笛 oot", "ocarina of time", "toki no ocarina", "the legend of zelda"),

            // Smash / Kirby / Star Fox / F-Zero / Nintendo First Party
            new Entry("任天堂明星大乱斗", "大乱斗64 ssb64 smash", "super smash bros", "nintendo all star"),
            new Entry("星之卡比64：水晶碎片", "卡比64 水晶碎片 kirby", "kirby 64", "kirby64", "hoshi no kirby"),
            new Entry("星际火狐64", "火狐64 莱拉特战争 sf64", "star fox 64", "starfox 64", "lylat wars"),
            new Entry("F-Zero X 未来赛车", "零式赛车 未来赛车 fzero", "f zero x", "f-zero x"),
            new Entry("水上摩托64", "波浪赛艇 冲浪摩托", "wave race 64"),
            new Entry("1080度滑雪", "1080滑雪 单板滑雪", "1080 snowboarding", "1080 ten eighty"),
            new Entry("飞行俱乐部64", "模拟飞行64 飞行员之翼", "pilotwings 64"),
            new Entry("越野摩托64", "火爆摩托64", "excitebike 64"),
            new Entry("罪与罚：地球的继承者", "罪与罚 地球继承者", "sin and punishment", "tsumi to batsu"),
            new Entry("动物森友会", "动物之森 动森", "doubutsu no mori", "animal forest", "animal crossing"),
            new Entry("牧场物语64", "牧场64 丰收之月", "harvest moon 64", "bokujou monogatari"),
            new Entry("定制机器人V2", "组合机器人v2", "custom robo v2"),
            new Entry("定制机器人", "组合机器人", "custom robo"),
            new Entry("不可思议的迷宫 风来的西林2", "风来西林2 鬼袭来", "fushigi no dungeon", "shiren"),
            new Entry("不可思议的计划J2", "奇迹计划j2", "wonder project j2"),
            new Entry("母爱3 / 地球冒险", "earthbound", "mother 3"),

            // Pokemon
            new Entry("宝可梦竞技场2", "口袋妖怪竞技场2 神奇宝贝竞技场2", "pokemon stadium 2", "pokemon stadium gs", "pokemon stadium gold"),
            new Entry("宝可梦竞技场", "口袋妖怪竞技场 神奇宝贝竞技场", "pokemon stadium"),
            new Entry("宝可梦随乐拍", "口袋妖怪摄影 神奇宝贝拍照", "pokemon snap"),
            new Entry("宝可梦方块联盟", "口袋妖怪方块", "pokemon puzzle league"),
            new Entry("你好皮卡丘", "皮卡丘你好 宝可梦皮卡丘", "hey you pikachu", "pikachu genki"),

            // Rare classics
            new Entry("黄金眼007", "007黄金眼 詹姆斯邦德", "goldeneye 007", "goldeneye"),
            new Entry("完美黑暗", "完美女煞星 完美暗黑 pd", "perfect dark"),
            new Entry("班卓熊大冒险2", "班卓与卡祖伊2 班卓熊2", "banjo tooie", "banjo-tooie"),
            new Entry("班卓熊大冒险", "班卓与卡祖伊 班卓熊", "banjo kazooie", "banjo-kazooie"),
            new Entry("松鼠库克的倒霉一天", "坏松鼠 康克尔 倒霉的一天", "conker s bad fur day", "conkers bad fur day", "conker"),
            new Entry("星际双子", "喷气力量双子星 双子星战队", "jet force gemini"),
            new Entry("爆裂军团", "爆破小队 拆迁特工", "blast corps", "blast dozer"),
            new Entry("杀手学堂黄金版", "杀手本能 黄金版", "killer instinct gold"),
            new Entry("米老鼠极速赛车", "米奇赛车", "mickey s speedway", "mickeys speedway"),

            // Action / Adventure / RPG / Horror
            new Entry("恶魔城64：默示录外传", "恶魔城外传 黑暗遗产", "castlevania legacy of darkness", "akumajou dracula mokushiroku gaiden"),
            new Entry("恶魔城64：默示录", "恶魔城64 默示录", "castlevania", "akumajou dracula"),
            new Entry("生化危机2", "恶灵古堡2 biohazard2 re2", "resident evil 2", "biohazard 2"),
            new Entry("皇家骑士团64", "奥伽战争64", "ogre battle 64"),
            new Entry("大盗伍佑卫门：新桃山大冒险", "大盗五右卫门 神秘忍者", "mystical ninja starring goemon", "ganbare goemon"),
            new Entry("大盗伍佑卫门2：大江户大回转", "五右卫门2", "goemon s great adventure", "goemons great adventure"),
            new Entry("摇摆少女", "顽皮精灵 淘气制造者", "mischief makers", "yuke yuke trouble makers"),
            new Entry("洛克人64", "洛克人DASH 钢之冒险心", "mega man 64", "rockman dash"),
            new Entry("雷曼2：大逃亡", "雷曼2 胜利大逃亡", "rayman 2"),
            new Entry("炸弹人64：第二次袭击", "炸弹人64二代", "bomberman 64 the second attack", "bomberman 64 2"),
            new Entry("炸弹人英雄", "爆裂炸弹人", "bomberman hero"),
            new Entry("炸弹人64", "爆弹人64", "bomberman 64", "baku bomberman"),
            new Entry("变色龙大冒险2", "变色龙2", "chameleon twist 2"),
            new Entry("变色龙大冒险", "变色龙", "chameleon twist"),
            new Entry("魔法手套", "手套大冒险", "glover"),
            new Entry("硅谷太空站", "太空站硅谷", "space station silicon valley"),
            new Entry("收获之躯", "异形收割", "body harvest"),
            new Entry("混血天堂", "异度天堂", "hybrid heaven"),
            new Entry("谍报任务：夺回", "绝地反击 掩体射击", "winback"),
            new Entry("碟中谍64", "不可能的任务", "mission impossible"),
            new Entry("暗影人", "影子侠", "shadow man"),
            new Entry("恶梦生物", "噩梦魔物", "nightmare creatures"),
            new Entry("圣铠传说", "铁手传说 暗黑破坏", "gauntlet legends"),
            new Entry("魔幻圣骑士 / 探险64", "幻想大陆64", "quest 64", "holy magic century", "eltale monsters"),
            new Entry("艾丁编年史：第一法师", "艾丁传奇", "aidyn chronicles"),
            new Entry("壁虎小子3", "壁虎特工3", "gex 3"),
            new Entry("壁虎小子64", "壁虎特工64", "gex 64"),
            new Entry("爆裂拳手 / 格斗力量64", "铁拳危机", "fighting force 64"),
            new Entry("神枪手杰特 / 爆裂弹头", "爆裂弹头 班盖欧", "bakuretsu muteki bangaioh", "bangai o", "bangaioh"),
            new Entry("蜘蛛侠64", "蜘蛛侠", "spider man", "spider-man"),
            new Entry("蝙蝠侠：未来之战", "未来蝙蝠侠", "batman beyond"),
            new Entry("印第安纳琼斯：炼狱机器", "夺宝奇兵", "indiana jones"),
            new Entry("007黑日危机", "黑日危机", "world is not enough"),

            // FPS / Sci-Fi / Star Wars
            new Entry("毁灭战士64", "毁灭战士 doom64", "doom 64"),
            new Entry("雷神之锤2", "雷神之锤二代 quake2", "quake ii", "quake 2"),
            new Entry("雷神之锤64", "雷神之锤 quake", "quake 64", "quake"),
            new Entry("毁灭公爵64", "公爵64", "duke nukem 64"),
            new Entry("毁灭公爵：零点时刻", "毁灭公爵外传", "duke nukem zero hour"),
            new Entry("恐龙猎人3：暗影遗忘", "图洛克3", "turok 3"),
            new Entry("恐龙猎人2：邪恶之种", "图洛克2", "turok 2"),
            new Entry("恐龙猎人：狂怒之战", "图洛克狂怒", "turok rage wars"),
            new Entry("恐龙猎人", "图洛克1", "turok"),
            new Entry("星球大战：侠盗中队", "星战 侠盗中队", "star wars rogue squadron", "rogue squadron"),
            new Entry("星球大战：帝国阴影", "星战 帝国暗影", "shadows of the empire"),
            new Entry("星球大战：魅影危机赛车", "星战赛车", "episode i racer", "star wars racer"),
            new Entry("星球大战：纳布之战", "星战 纳布战役", "battle for naboo"),
            new Entry("海克斯魔域64", "异教徒64", "hexen"),
            new Entry("遗忘空间64", "失落空间", "forsaken 64"),
            new Entry("星球大战前线 / 武装直升机", "武装直升机", "nuclear strike 64", "chopper attack"),

            // Racing / Sports / Fighting
            new Entry("山脊赛车64", "山脊64", "ridge racer 64"),
            new Entry("极速飞梭64", "反重力赛车64", "wipeout 64"),
            new Entry("水上狂飙", "雷霆快艇 激流快艇", "hydro thunder"),
            new Entry("滑雪小子2", "雪板小子2", "snowboard kids 2"),
            new Entry("滑雪小子", "雪板小子", "snowboard kids"),
            new Entry("甲壳虫冒险赛车", "甲壳虫赛车", "beetle adventure racing"),
            new Entry("旧金山极速狂飙2049", "极速狂飙2049", "san francisco rush 2049", "rush 2049"),
            new Entry("旧金山极速狂飙", "极速狂飙", "san francisco rush", "rush 2"),
            new Entry("环游美国赛车", "疯狂美国赛车", "cruis n usa", "cruisn usa"),
            new Entry("环游世界赛车", "疯狂世界赛车", "cruis n world", "cruisn world"),
            new Entry("极速异域赛车", "异域赛车", "cruis n exotica", "cruisn exotica"),
            new Entry("顶级拉力赛", "极品拉力赛", "top gear rally", "top gear overdrive", "top gear hyper"),
            new Entry("极速卡丁车 / 火箭飞车", "极速车轮", "re volt", "re-volt"),
            new Entry("托尼霍克职业滑板3", "滑板3 thps3", "tony hawk s pro skater 3", "tony hawks pro skater 3"),
            new Entry("托尼霍克职业滑板2", "滑板2 thps2", "tony hawk s pro skater 2", "tony hawks pro skater 2"),
            new Entry("托尼霍克职业滑板", "滑板1 thps", "tony hawk s pro skater", "tony hawks pro skater"),
            new Entry("实况足球64 / 国际超级巨星足球", "实况足球 iss64", "international superstar soccer", "j league perfect striker", "jikkyou world soccer"),
            new Entry("世界足球64 / FIFA", "fifa足球", "fifa 99", "fifa 98", "fifa 64", "world cup 98"),
            new Entry("NBA 街头篮球64", "nba篮球", "nba hangtime", "nba courtside", "nba live", "nba jam"),
            new Entry("NFL 闪电橄榄球", "橄榄球", "nfl blitz"),
            new Entry("WWF 绝不留情", "摔角 绝不留情", "wwf no mercy"),
            new Entry("WWF 摔角狂热2000", "摔角狂热", "wwf wrestlemania 2000"),
            new Entry("WCW vs nWo 世界摔角", "世界摔角", "wcw vs nwo", "wcw nwo"),
            new Entry("真人快打三部曲", "真人快打合集 mk", "mortal kombat trilogy"),
            new Entry("真人快打4", "真人快打4代 mk4", "mortal kombat 4"),
            new Entry("真人快打神话：绝对零度", "绝对零度", "mortal kombat mythologies"),
            new Entry("格斗之王 / 飞龙之拳", "飞龙之拳", "flying dragon", "hiryu no ken"),
            new Entry("粘土战士63⅓", "黏土战士", "clayfighter"),
            new Entry("爆裂拳击", "爆笑拳击", "ready 2 rumble"),
            new Entry("暗黑裂隙", "黑暗裂缝", "dark rift"),

            // Strategy / Puzzle / Anime / Japan Classics
            new Entry("星际争霸64", "星际64 sc64", "starcraft 64"),
            new Entry("命令与征服64", "红色警戒 命令与征服", "command conquer", "command and conquer"),
            new Entry("百战天虫：末日浩劫", "百战天虫 虫虫大作战", "worms armageddon"),
            new Entry("模拟城市2000", "模拟城市", "sim city 2000", "simcity 2000"),
            new Entry("俄罗斯方块球", "立体方块", "tetrisphere"),
            new Entry("新俄罗斯方块", "新方块", "new tetris"),
            new Entry("迪士尼魔法俄罗斯方块", "魔法方块", "magical tetris challenge"),
            new Entry("噗哟噗哟太阳64", "魔法气泡 噗哟噗哟", "puyo puyo"),
            new Entry("泡泡龙方块64", "泡泡龙", "bust a move", "bust-a-move"),
            new Entry("毁灭怪兽世界巡游", "大猩猩拆楼 狂暴怪兽", "rampage"),
            new Entry("超级机器人大战64", "机战64 srw64", "super robot taisen 64", "super robot wars 64"),
            new Entry("新世纪福音战士64", "eva 新世纪福音战士", "neon genesis evangelion", "shinseiki evangelion"),
            new Entry("哆啦A梦：野比与三个精灵石", "机器猫 哆啦a梦", "doraemon"),
            new Entry("电车GO! 64", "电车go 模拟电车", "densha de go"),
            new Entry("Q版赛车64", "迷你赛车", "choro q 64", "penny racers"),
            new Entry("吃豆人小姐：迷宫狂潮", "吃豆人", "ms pac man", "ms. pac-man"),
            new Entry("送报童64", "报童", "paperboy"),
            new Entry("微缩赛车 / 玩具兵大战", "玩具兵 绿色兵团", "army men"),
            new Entry("异形风暴 / 恐龙战队", "恐龙战队", "power rangers"),
            new Entry("汤姆和杰瑞：铁拳乱斗", "猫和老鼠", "tom and jerry"),
            new Entry("兔八哥 / 乐一通", "乐一通 鸭子", "duck dodgers", "taz express", "bugs bunny"),
            new Entry("迪士尼泰山", "人猿泰山", "tarzan"),
            new Entry("玩具总动员2", "玩具总动员", "toy story 2"),
            new Entry("虫虫危机", "虫虫特工队", "a bug s life", "a bugs life"),
            new Entry("史酷比：经典惊魂", "史酷比", "scooby doo", "scooby-doo"),
            new Entry("鲁邦三世 / 游戏王 / 蜡笔小新", "蜡笔小新", "crayon shin")
    };

    private N64ChineseTitles() {
    }

    private static String normalize(String raw) {
        if (TextUtils.isEmpty(raw)) {
            return "";
        }
        String s = raw.toLowerCase(Locale.ROOT);
        // Strip region/dump tags like (U), (J), [!], [b1]
        s = s.replaceAll("\\([^)]*\\)", " ");
        s = s.replaceAll("\\[[^\\]]*]", " ");
        // Replace punctuation/separators with spaces
        s = s.replaceAll("[^a-z0-9\\u4e00-\\u9fff]+", " ").trim();
        return s;
    }

    private static Entry findEntry(String goodName, String headerName, String displayName) {
        String nGood = normalize(goodName);
        String nHeader = normalize(headerName);
        String nDisplay = normalize(displayName);
        if (nGood.isEmpty() && nHeader.isEmpty() && nDisplay.isEmpty()) {
            return null;
        }
        for (Entry e : CATALOG) {
            for (String key : e.keys) {
                if ((!nGood.isEmpty() && nGood.contains(key))
                        || (!nHeader.isEmpty() && nHeader.contains(key))
                        || (!nDisplay.isEmpty() && nDisplay.contains(key))) {
                    return e;
                }
            }
        }
        return null;
    }

    /**
     * Returns the matched Simplified Chinese title for an N64 ROM, or null if not in catalog.
     */
    public static String findChineseTitle(String goodName, String headerName, String displayName) {
        Entry e = findEntry(goodName, headerName, displayName);
        return e != null ? e.zhTitle : null;
    }

    /**
     * Returns true if the active UI locale is Simplified/Traditional Chinese.
     */
    public static boolean isChineseUi(Context context) {
        if (context == null) {
            return false;
        }
        Locale locale = context.getResources().getConfiguration().getLocales().get(0);
        return locale != null && "zh".equalsIgnoreCase(locale.getLanguage());
    }

    /**
     * Checks whether a single lowercased search token matches the ROM's Chinese title or aliases.
     */
    public static boolean matchesToken(String goodName, String headerName, String displayName, String lowerToken) {
        if (TextUtils.isEmpty(lowerToken)) {
            return true;
        }
        Entry e = findEntry(goodName, headerName, displayName);
        if (e == null) {
            return false;
        }
        if (e.zhTitle.toLowerCase(Locale.ROOT).contains(lowerToken)) {
            return true;
        }
        return !e.aliases.isEmpty() && e.aliases.contains(lowerToken);
    }
}
