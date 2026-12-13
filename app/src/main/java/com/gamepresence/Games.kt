package com.gamepresence

data class GameInfo(
    val pkg: String,
    val name: String,
    val builtin: Boolean,
    /** Discord application id, when Discord already knows this game. */
    val discordId: String? = null,
)

/**
 * Discord publishes a list of "detectable" applications, but it only contains
 * Windows/macOS/Linux executables — there is no Android package name in it. So
 * the mapping from phone package to game has to live here.
 *
 * This is a starting point, not a complete list. Anything missing can be added
 * from the Games screen, which reads the real app label off the device.
 */
object BuiltinGames {

    val map: Map<String, String> = mapOf(
        // Supercell
        "com.supercell.clashroyale" to "Clash Royale",
        "com.supercell.clashofclans" to "Clash of Clans",
        "com.supercell.brawlstars" to "Brawl Stars",
        "com.supercell.hayday" to "Hay Day",
        "com.supercell.squad" to "Squad Busters",
        "com.supercell.clashmini" to "Clash Mini",

        // Shooters / battle royale
        "com.tencent.ig" to "PUBG Mobile",
        "com.rekoo.pubgm" to "PUBG Mobile",
        "com.pubg.imobile" to "Battlegrounds Mobile India",
        "com.pubg.newstate" to "PUBG: New State",
        "com.activision.callofduty.shooter" to "Call of Duty: Mobile",
        "com.garena.game.codm" to "Call of Duty: Mobile",
        "com.dts.freefireth" to "Free Fire",
        "com.dts.freefiremax" to "Free Fire MAX",
        "com.epicgames.fortnite" to "Fortnite",
        "com.ea.gp.apexlegendsmobilefps" to "Apex Legends Mobile",
        "com.proxima.dfm" to "Arena Breakout",
        "com.netease.idv.googleplay" to "Identity V",
        "com.bhvr.deadbydaylight" to "Dead by Daylight Mobile",

        // MOBA / strategy
        "com.mobile.legends" to "Mobile Legends: Bang Bang",
        "com.riotgames.league.wildrift" to "League of Legends: Wild Rift",
        "com.riotgames.league.teamfighttactics" to "Teamfight Tactics",
        "com.riotgames.legendsofruneterra" to "Legends of Runeterra",
        "com.ngame.allstar.eu" to "Arena of Valor",
        "com.levelinfinite.sgameGlobal" to "Honor of Kings",
        "com.riotgames.valorant" to "VALORANT Mobile",

        // miHoYo / HoYoverse
        "com.miHoYo.GenshinImpact" to "Genshin Impact",
        "com.miHoYo.Yuanshen" to "Genshin Impact",
        "com.HoYoverse.hkrpgoversea" to "Honkai: Star Rail",
        "com.miHoYo.bh3oversea" to "Honkai Impact 3rd",
        "com.HoYoverse.Nap" to "Zenless Zone Zero",
        "com.kurogame.wutheringwaves.global" to "Wuthering Waves",
        "com.kurogame.grayraven.en" to "Punishing: Gray Raven",
        "com.levelinfinite.hotta.gp" to "Tower of Fantasy",

        // Sandbox / survival
        "com.roblox.client" to "Roblox",
        "com.mojang.minecraftpe" to "Minecraft",
        "com.studiowildcard.wardrumstudios.ark" to "ARK: Survival Evolved",
        "com.netease.mrzhna" to "LifeAfter",
        "com.and.games505.TerrariaPaid" to "Terraria",
        "com.chucklefish.stardewvalley" to "Stardew Valley",

        // Casual / arcade
        "com.innersloth.spacemafia" to "Among Us",
        "com.kitkagames.fallbuddies" to "Stumble Guys",
        "com.kiloo.subwaysurf" to "Subway Surfers",
        "com.king.candycrushsaga" to "Candy Crush Saga",
        "com.king.candycrushsodasaga" to "Candy Crush Soda Saga",
        "com.miniclip.eightballpool" to "8 Ball Pool",
        "com.fingersoft.hillclimb" to "Hill Climb Racing",
        "com.fingersoft.hcr2" to "Hill Climb Racing 2",
        "com.robtopx.geometryjump" to "Geometry Dash",
        "com.ninjakiwi.bloonstd6" to "Bloons TD 6",
        "com.ea.game.pvz2_row" to "Plants vs. Zombies 2",
        "com.playrix.homescapes" to "Homescapes",
        "com.playrix.gardenscapes" to "Gardenscapes",
        "com.playrix.township" to "Township",
        "com.moonactive.coinmaster" to "Coin Master",
        "com.peoplefun.wordcross" to "Wordscapes",
        "com.noodlecake.altosodyssey" to "Alto's Odyssey",
        "com.ustwo.monumentvalley" to "Monument Valley",
        "com.ustwo.monumentvalley2" to "Monument Valley 2",
        "com.tgc.sky.android" to "Sky: Children of the Light",
        "com.poncle.vampiresurvivors" to "Vampire Survivors",
        "com.playstack.balatro.android" to "Balatro",
        "com.nvsgames.snap" to "MARVEL SNAP",
        "com.humble.SlayTheSpire" to "Slay the Spire",
        "com.playdigious.deadcells.mobile" to "Dead Cells",

        // Location / AR
        "com.nianticlabs.pokemongo" to "Pokémon GO",
        "com.nianticlabs.pikmin" to "Pikmin Bloom",
        "com.nianticlabs.monsterhunter" to "Monster Hunter Now",

        // Racing / sports
        "com.ea.games.r3_row" to "Real Racing 3",
        "com.gameloft.android.ANMP.GloftA9HM" to "Asphalt 9: Legends",
        "com.gameloft.android.ANMP.GloftA8HM" to "Asphalt 8: Airborne",
        "jp.konami.pesam" to "eFootball",
        "com.ea.gp.fifamobile" to "FIFA Mobile",
        "com.Psyonix.RL2D" to "Rocket League Sideswipe",

        // PC ports / RPGs
        "com.blizzard.diablo.immortal" to "Diablo Immortal",
        "com.blizzard.wtcg.hearthstone" to "Hearthstone",
        "com.jagex.osrs" to "Old School RuneScape",
        "com.jagex.runescape" to "RuneScape",
        "com.rockstargames.gtasa" to "GTA: San Andreas",
        "com.rockstargames.gtavc" to "GTA: Vice City",
        "com.rockstargames.gta3" to "GTA III",
        "com.rockstargames.bully" to "Bully",
        "jp.pokemon.pokemonunite" to "Pokémon UNITE",
        "com.YoStarEN.Arknights" to "Arknights",
        "com.YoStarEN.AzurLane" to "Azur Lane",
        "com.nexon.bluearchive" to "Blue Archive",
        "com.proximabeta.nikke" to "GODDESS OF VICTORY: NIKKE",
        "com.lilithgame.roc.gp" to "Rise of Kingdoms",
        "com.lilithgame.hgame.gp" to "AFK Arena",
        "com.kingsgroup.sos" to "State of Survival",
        "com.igg.android.lordsmobile" to "Lords Mobile",
        "com.ubisoft.brawl" to "Brawlhalla",
    )

    /** Games Discord itself would recognise by name; kept for quick lookup. */
    fun isKnown(pkg: String): Boolean = map.containsKey(pkg)
}
