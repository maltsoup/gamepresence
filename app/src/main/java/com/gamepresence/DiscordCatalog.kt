package com.gamepresence

/**
 * Discord application id for games Discord already knows about.
 *
 * Generated from https://discord.com/api/v9/applications/detectable — every
 * entry here is a real registered Discord application, so presence can be
 * published under the game's own identity with no developer account involved.
 *
 * Only games that Discord tracks are listed. Mobile-only titles without an
 * entry (Brawl Stars, Wild Rift, Pokemon GO, ...) need a custom application id
 * from the developer portal, or they stay in preview mode.
 */
object DiscordCatalog {

    /** package name -> Discord application id */
    val byPackage: Map<String, String> = mapOf(
        "com.supercell.clashroyale" to "1420796862369239162",
        "com.supercell.clashofclans" to "1441990808399253575",
        "com.dts.freefireth" to "1441993244895477830",
        "com.dts.freefiremax" to "1441993244895477830",
        "com.epicgames.fortnite" to "1402418703554842694",
        "com.proxima.dfm" to "1494048538529628430",
        "com.netease.idv.googleplay" to "1442732414437822469",
        "com.bhvr.deadbydaylight" to "357607133254254632",
        "com.mobile.legends" to "1441992389232165056",
        "com.riotgames.league.teamfighttactics" to "1544195652903247973",
        "com.riotgames.legendsofruneterra" to "1402418693958275202",
        "com.miHoYo.GenshinImpact" to "762434991303950386",
        "com.miHoYo.Yuanshen" to "762434991303950386",
        "com.HoYoverse.hkrpgoversea" to "1121201675240210523",
        "com.miHoYo.bh3oversea" to "1124351937098301590",
        "com.HoYoverse.Nap" to "1257819671114289184",
        "com.kurogame.wutheringwaves.global" to "1247227126416146462",
        "com.kurogame.grayraven.en" to "1442737615211069602",
        "com.levelinfinite.hotta.gp" to "1355934660961501254",
        "com.roblox.client" to "363445589247131668",
        "com.mojang.minecraftpe" to "1402418491272986635",
        "com.studiowildcard.wardrumstudios.ark" to "356887282982191114",
        "com.and.games505.TerrariaPaid" to "1402418344912752671",
        "com.chucklefish.stardewvalley" to "359509387670192128",
        "com.innersloth.spacemafia" to "1402418440685486130",
        "com.kitkagames.fallbuddies" to "1124351876033425529",
        "com.king.candycrushsaga" to "1440139657655353394",
        "com.king.candycrushsodasaga" to "1441991036334243901",
        "com.fingersoft.hillclimb" to "1440140513306218616",
        "com.robtopx.geometryjump" to "356942674672091136",
        "com.ninjakiwi.bloonstd6" to "1402418571715543120",
        "com.playrix.homescapes" to "1441992433708695623",
        "com.playrix.gardenscapes" to "1504681081515937952",
        "com.playrix.township" to "1441991772195786762",
        "com.ustwo.monumentvalley" to "1124357856565674167",
        "com.tgc.sky.android" to "1227770132994986035",
        "com.poncle.vampiresurvivors" to "1334673895453884566",
        "com.playstack.balatro.android" to "1209665818464358430",
        "com.nvsgames.snap" to "1067552066454695965",
        "com.humble.SlayTheSpire" to "1402418606364688549",
        "com.playdigious.deadcells.mobile" to "1402418233633669170",
        "com.gameloft.android.ANMP.GloftA9HM" to "1124351901702570034",
        "com.gameloft.android.ANMP.GloftA8HM" to "1440139704467980390",
        "jp.konami.pesam" to "1174039404919144448",
        "com.blizzard.diablo.immortal" to "1124353329640783962",
        "com.blizzard.wtcg.hearthstone" to "356875890958925834",
        "com.jagex.osrs" to "1180205756998488064",
        "com.jagex.runescape" to "357606832899883008",
        "com.rockstargames.gtasa" to "363447565905166336",
        "com.rockstargames.gtavc" to "451544294432702474",
        "com.rockstargames.gta3" to "464434670646460427",
        "com.rockstargames.bully" to "1440139609400152084",
        "com.YoStarEN.Arknights" to "1441993124996972685",
        "com.YoStarEN.AzurLane" to "1445984291879260201",
        "com.nexon.bluearchive" to "1390512760860704889",
        "com.proximabeta.nikke" to "1493468373311422615",
        "com.lilithgame.roc.gp" to "1441992604911665204",
        "com.lilithgame.hgame.gp" to "1441993110669230191",
        "com.kingsgroup.sos" to "1440541000874590360",
        "com.igg.android.lordsmobile" to "1124352468223012984",
        "com.ubisoft.brawl" to "356944273133928458",
    )

    fun idFor(pkg: String): String? = byPackage[pkg]
}
