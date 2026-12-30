package com.example.game.assets

import com.example.game.model.Level
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.example.game.render.BodyShapes
import com.example.game.render.CombatSheets
import com.example.game.render.SceneSheets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.withContext

/**
 * Loads and caches all real pre-processed KAGE F01 artwork:
 * - 6 parallax layers (F01-L00 .. F01-L05)
 * - 4 zone artworks (F01-Z01_A .. F01-Z04_A)
 * - cut-out transparent poses for E01 and E02, the drawings of the Guardian, and the folder of the Kage of the stage
 */
class KageAssetStore(
    val l00Sky: ImageBitmap,
    val l01Mountains: ImageBitmap,
    val l02Midground: ImageBitmap,
    val yard: ImageBitmap,
    val l03NearBg: ImageBitmap,
    val l03End: ImageBitmap,
    val l04Terrain: ImageBitmap,
    val l04Reverse: ImageBitmap,
    val l05Foreground: ImageBitmap,
    val shrineArt: ImageBitmap,
    val zoneArt: List<ImageBitmap>,
    // The hero of the stage
    val kage: KageLook,
    // Every Kage there is to choose from in the arena, the hero first. Only the hero is in memory; look() brings another
    val versions: List<String>,
    private val readLook: (String) -> KageLook,
    // E01 Errante de Cinza
    val e01Idle: ImageBitmap,
    val e01Walk: List<ImageBitmap>,
    val e01Windup: ImageBitmap,
    val e01Attack: ImageBitmap,
    val e01Hit: ImageBitmap,
    val e01Stagger: ImageBitmap,
    val e01Dead: ImageBitmap,
    // E02 Vigia de Papel
    val e02Idle: ImageBitmap,
    val e02Walk: ImageBitmap,
    val e02Aim: ImageBitmap,
    val e02Shoot: ImageBitmap,
    val e02Reload: ImageBitmap,
    val e02Hit: ImageBitmap,
    val e02Stagger: ImageBitmap,
    val e02Dead: ImageBitmap,
    // B01 Guardião de Cinzas
    val guardian: GuardianLook,
    // Prepared lights of the sword
    val vfx: CombatSheets,
    // Fire, lamps, mist and sky
    val scene: SceneSheets,
    // Where the body runs in each drawing
    val shapes: BodyShapes,
    // E03 Barrigudo de Carvão
    val e03: Map<String, ImageBitmap>,
    // The rooms of the phase, read as Kage goes
    val rooms: RoomArt,
    /** The phase itself: rooms, fights, words. */
    val level: Level
) {
    /** The drawings of one version. Slow for the ones that are not the hero. */
    suspend fun look(id: String): KageLook = if (id == kage.id) kage else withContext(Dispatchers.IO) { readLook(id) }

    companion object {
        private fun decodeAsset(context: Context, path: String): ImageBitmap {
            val opts = BitmapFactory.Options().apply {
                inPreferredConfig = Bitmap.Config.ARGB_8888
                inScaled = false
            }
            return context.assets.open(path).use { stream ->
                BitmapFactory.decodeStream(stream, null, opts)?.asImageBitmap()
                    ?: error("Falha ao carregar asset: $path")
            }
        }

        /** The painting of the title. It isn't kept: ten megabytes that the fight has no use for. */
        suspend fun cover(context: Context): ImageBitmap = withContext(Dispatchers.IO) { decodeAsset(context, "menu/capa.webp") }

        /** A picture of a scene, only while the scene runs. Null when there is none: the words go on over the dark. */
        suspend fun picture(context: Context, name: String): ImageBitmap? = withContext(Dispatchers.IO) { runCatching { decodeAsset(context, "$name.webp") }.getOrNull() }

        suspend fun load(context: Context): KageAssetStore = withContext(Dispatchers.IO) {
            fun p(name: String) = decodeAsset(context, "parallax/$name")
            fun z(name: String) = decodeAsset(context, "zones/$name")
            fun v(name: String) = decodeAsset(context, "vfx/$name.webp")
            fun c(name: String) = decodeAsset(context, "cena/$name.webp")
            val drawings = HashMap<String, ImageBitmap>()
            fun s(name: String) = decodeAsset(context, "sprites/$name").also { drawings[name.removeSuffix(".png")] = it }

            // Many drawings, so they are read alongside the rest
            val guardian = async {
                val names = context.assets.list("guardiao").orEmpty().filter { it.endsWith(".webp") }
                val pictures = names.chunked(names.size / 3 + 1).map { part -> async { part.map { it.removeSuffix(".webp") to decodeAsset(context, "guardiao/$it") } } }.awaitAll().flatten().toMap()
                val shapes = BodyShapes.read(context.assets.open("guardiao/medidas.txt").use { it.reader().readText() }, pictures)
                GuardianLook(pictures, shapes, pictures.getValue("pedra_solta"), pictures.getValue("anel"))
            }
            val measures = context.assets.open("sprites/medidas.txt").use { it.reader().readText() }
            val list = { path: String -> context.assets.list(path).orEmpty().toList() }
            fun look(id: String, base: KageLook?) = KageLook.read(id, base, list, { decodeAsset(context, it) }, { path -> context.assets.open(path).use { it.reader().readText() } })
            val kage = look(KageLook.HERO, null)

            KageAssetStore(
                l00Sky = p("f01_l00.jpg"),
                l01Mountains = p("f01_l01.png"),
                l02Midground = p("f01_l02.webp"),
                yard = p("f01_patio.webp"),
                l03NearBg = p("f01_l03.webp"),
                l03End = p("f01_l03_fim.webp"),
                l04Terrain = p("f01_l04.webp"),
                l04Reverse = p("f01_l04b.webp"),
                l05Foreground = p("f01_l05.webp"),
                shrineArt = p("f01_santuario.jpg"),
                zoneArt = listOf(
                    z("f01_z01.jpg"),
                    z("f01_z02.jpg"),
                    z("f01_z03.jpg"),
                    z("f01_z04.jpg")
                ),
                kage = kage,
                versions = listOf(kage.id) + (list("kage") - kage.id).sorted(),
                readLook = { look(it, kage) },
                e01Idle = s("e01_idle.png"),
                e01Walk = listOf(s("e01_walk_0.png"), s("e01_walk_1.png")),
                e01Windup = s("e01_windup.png"),
                e01Attack = s("e01_attack.png"),
                e01Hit = s("e01_hit.png"),
                e01Stagger = s("e01_stagger.png"),
                e01Dead = s("e01_dead.png"),
                e02Idle = s("e02_idle.png"),
                e02Walk = s("e02_walk.png"),
                e02Aim = s("e02_aim.png"),
                e02Shoot = s("e02_shoot.png"),
                e02Reload = s("e02_reload.png"),
                e02Hit = s("e02_hit.png"),
                e02Stagger = s("e02_stagger.png"),
                e02Dead = s("e02_dead.png"),
                guardian = guardian.await(),
                vfx = CombatSheets(
                    ribbon = v("fita"),
                    steelRibbon = v("fita_aco"),
                    steelThrust = v("estocada_aco"),
                    steelBurst = v("estouro_aco"),
                    steelSlam = v("pancada_aco"),
                    thrust = v("estocada"),
                    burst = v("estouro"),
                    emberBurst = v("brasa"),
                    bolt = v("raio"),
                    slam = v("pancada"),
                    crack = v("racha"),
                    crackLight = v("racha_luz"),
                    glow = v("luz"),
                    ashRibbon = v("fita_cinza"),
                    emberSlam = v("pancada_brasa"),
                    emberCrack = v("racha_luz_brasa"),
                    arrow = v("flecha"),
                    aim = v("mira"),
                    glint = v("lampejo"),
                    soft = v("brilho"),
                    emberWave = v("onda_brasa"),
                    ashColumn = v("coluna")
                ),
                scene = SceneSheets(
                    fire = c("fogo"), firewood = c("lenha"), warmth = c("luz_quente"), smoke = c("fumaca"), mist = c("nevoa"),
                    post = c("poste"), lamp = c("lanterna"), clouds = c("clarao"), farBolt = c("raio_longe"),
                    shrine = c("lanterna_pedra"), scroll = c("registro"), grass = c("capim"), puddle = c("poca"),
                    moonlight = c("luar"), lens = c("lente")
                ),
                e03 = listOf("idle", "walk", "windup", "attack", "recover", "hit", "stagger", "dead").associateWith { s("e03_$it.png") },
                shapes = BodyShapes.read(measures, drawings),
                rooms = RoomArt { decodeAsset(context, "$it.webp") },
                level = Level.read(context.assets.open("fases/fase-1.json").use { it.reader().readText() })
            )
        }
    }
}
