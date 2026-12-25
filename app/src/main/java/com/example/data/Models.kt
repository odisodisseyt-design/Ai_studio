package com.example.data

enum class ServerPresetType(
    val displayName: String,
    val badge: String,
    val repoHint: String,
) {
    LILIPIXEL(
        displayName = "LiliPixel-V1-190M",
        badge = "DiT • 191M",
        repoHint = "Pinkstack/LiliPixel-V1-190M",
    ),
    NGENSPRITE(
        displayName = "NgenSprite",
        badge = "Studio • MCP",
        repoHint = "cupskeee/NgenSprite",
    ),
    CUSTOM(
        displayName = "Свой сервер",
        badge = "REST / API",
        repoHint = "Локальный HTTP endpoint",
    ),
}

enum class ProtocolAdapter(
    val displayName: String,
    val shortName: String,
    val description: String,
    val defaultPath: String,
    val defaultHealthPath: String,
) {
    BRIDGE_REST(
        displayName = "SpriteChat Bridge (FastAPI)",
        shortName = "Bridge REST",
        description = "POST /generate → PNG или JSON base64. Рекомендуется для LiliPixel-V1-190M и NgenSprite.",
        defaultPath = "/generate",
        defaultHealthPath = "/health",
    ),
    NGENSPRITE_MCP(
        displayName = "NgenSprite MCP (JSON-RPC)",
        shortName = "MCP HTTP",
        description = "POST /mcp с tools/call для удалённого управления NgenSprite MCP сервером.",
        defaultPath = "/mcp",
        defaultHealthPath = "/health",
    ),
    SD_WEBUI(
        displayName = "SD WebUI / Forge (A1111)",
        shortName = "SD WebUI",
        description = "POST /sdapi/v1/txt2img (или img2img при прикреплении референса/маски).",
        defaultPath = "/sdapi/v1/txt2img",
        defaultHealthPath = "/sdapi/v1/sd-models",
    ),
    OPENAI_IMAGES(
        displayName = "OpenAI-совместимый API",
        shortName = "OpenAI API",
        description = "POST /v1/images/generations с ответом b64_json.",
        defaultPath = "/v1/images/generations",
        defaultHealthPath = "/v1/models",
    ),
}

enum class NgenEngine(val id: String, val label: String) {
    AUTO("auto", "Авто (по ПК)"),
    LILIPIXEL("lilipixel", "LiliPixel"),
    PROCEDURAL("procedural", "Procedural"),
    SD15("sd15", "SD 1.5"),
    SDXL("sdxl", "SDXL"),
    FLUX2_KLEIN("flux2_klein", "FLUX.2 klein"),
}

enum class PixelLabMode(
    val id: String,
    val label: String,
    val hint: String,
) {
    SPRITE("sprite", "Спрайт", "Обычная генерация персонажа или предмета"),
    ROTATE("rotate", "4/8 видов", "Повороты персонажа для RPG и top-down игр"),
    ANIMATE("animate", "Анимация", "Кадры ходьбы, атаки или стойки + склейка в спрайтшит"),
    TILESET("tileset", "Тайлсет", "Бесшовная текстура/тайл для карт и окружения"),
    INPAINT("inpaint", "Правка", "Перерисовка выбранной маски поверх спрайта"),
}

enum class CameraView(val id: String, val label: String, val promptTag: String) {
    SIDE("side", "Сбоку", "side view"),
    TOP_DOWN("top_down", "Top-down", "top-down view"),
    ISOMETRIC("isometric", "Изометрия", "isometric view"),
}

enum class AnimationAction(val id: String, val label: String, val promptTag: String) {
    IDLE("idle", "Стойка", "idle breathing animation frame"),
    WALK("walk", "Ходьба", "walk cycle animation frame"),
    RUN("run", "Бег", "running cycle animation frame"),
    ATTACK("attack", "Атака", "attack swing animation frame"),
    JUMP("jump", "Прыжок", "jumping animation frame"),
}

enum class TilesetFormat(val id: String, val label: String, val promptTag: String) {
    SQUARE("square", "Top-down", "seamless top-down game tile texture"),
    ISOMETRIC("isometric", "Изометрия", "isometric game terrain tile"),
    PLATFORMER("platformer", "Платформер", "2d platformer side-view ground tile"),
    HEX("hex", "Гекс", "hexagonal strategy map tile"),
}

enum class ConnectionState {
    UNKNOWN,
    CHECKING,
    ONLINE,
    OFFLINE,
}

enum class MessageRole {
    USER,
    MODEL,
    ERROR,
}

enum class PreviewBgMode(val label: String) {
    CHECKER("Сетка"),
    DARK("Тёмный"),
    LIGHT("Светлый"),
}

enum class AppTab {
    CHAT,
    GALLERY,
    SERVERS,
}

data class GenerationParams(
    val size: Int = 32,
    val steps: Int = 30,
    val guidanceScale: Float = 3.0f,
    val seed: Long? = null,
    val batchSize: Int = 1,
    val transparentBg: Boolean = true,
    val realismMode: Boolean = false,
    val negativePrompt: String = "",
    val engine: String = NgenEngine.AUTO.id,
    val mode: PixelLabMode = PixelLabMode.SPRITE,
    val cameraView: CameraView = CameraView.SIDE,
    val directionsCount: Int = 4,
    val animationAction: AnimationAction = AnimationAction.WALK,
    val animationFrames: Int = 4,
    val tilesetFormat: TilesetFormat = TilesetFormat.SQUARE,
) {
    fun buildEffectivePrompt(rawPrompt: String, preset: ServerPresetType): String {
        var result = rawPrompt.trim()
        if (result.isEmpty()) return result

        // Add PixelLab-style structural tags to guide local models cleanly
        when (mode) {
            PixelLabMode.SPRITE -> Unit
            PixelLabMode.ROTATE -> {
                if (!result.lowercase().contains("view")) {
                    result = "$result, ${cameraView.promptTag}, character turnaround ${directionsCount} directions"
                }
            }
            PixelLabMode.ANIMATE -> {
                if (!result.lowercase().contains("animation")) {
                    result = "$result, ${animationAction.promptTag}, ${cameraView.promptTag}"
                }
            }
            PixelLabMode.TILESET -> {
                if (!result.lowercase().contains("tile")) {
                    result = "$result, ${tilesetFormat.promptTag}, seamless repeating edges"
                }
            }
            PixelLabMode.INPAINT -> {
                if (!result.lowercase().contains("pixel art")) {
                    result = "$result, matching pixel art style"
                }
            }
        }

        if (preset == ServerPresetType.LILIPIXEL) {
            if (size == 64 && realismMode) {
                if (!result.lowercase().startsWith("realistic photo")) {
                    result = "realistic photo, $result"
                }
            } else if (size <= 32 && transparentBg && mode != PixelLabMode.TILESET) {
                if (!result.lowercase().contains("transparent background")) {
                    result = "$result, transparent background"
                }
            }
        }
        return result
    }

    fun effectiveBatchSize(): Int = when (mode) {
        PixelLabMode.ROTATE -> directionsCount.coerceIn(1, 8)
        PixelLabMode.ANIMATE -> animationFrames.coerceIn(1, 8)
        else -> batchSize.coerceIn(1, 4)
    }
}

data class ServerConnectionStatus(
    val state: ConnectionState = ConnectionState.UNKNOWN,
    val latencyMs: Long? = null,
    val message: String? = null,
    val checkedAt: Long = 0L,
)

data class PromptSuggestion(
    val label: String,
    val prompt: String,
    val size: Int,
    val transparent: Boolean = true,
    val realism: Boolean = false,
    val mode: PixelLabMode = PixelLabMode.SPRITE,
    val cameraView: CameraView = CameraView.SIDE,
    val animationAction: AnimationAction = AnimationAction.WALK,
    val tilesetFormat: TilesetFormat = TilesetFormat.SQUARE,
)

object PromptPresets {
    val items = listOf(
        PromptSuggestion(
            label = "Зелье 16×16",
            prompt = "glowing red health potion bottle with cork stopper",
            size = 16,
            transparent = true,
        ),
        PromptSuggestion(
            label = "Рыцарь 32×32",
            prompt = "chibi pixel art knight in silver armor holding a sword",
            size = 32,
            transparent = true,
        ),
        PromptSuggestion(
            label = "4 вида (RPG)",
            prompt = "pixel art mage with blue cloak and wooden staff",
            size = 32,
            transparent = true,
            mode = PixelLabMode.ROTATE,
            cameraView = CameraView.TOP_DOWN,
        ),
        PromptSuggestion(
            label = "Ходьба 4 к.",
            prompt = "cute orange cat hero",
            size = 32,
            transparent = true,
            mode = PixelLabMode.ANIMATE,
            animationAction = AnimationAction.WALK,
        ),
        PromptSuggestion(
            label = "Тайл травы",
            prompt = "mossy cobblestone dungeon floor with tiny grass tufts",
            size = 32,
            transparent = false,
            mode = PixelLabMode.TILESET,
            tilesetFormat = TilesetFormat.SQUARE,
        ),
        PromptSuggestion(
            label = "Кибер-город 64×64",
            prompt = "rainy neon cyberpunk alley at night with glowing signs on dark blue background",
            size = 64,
            transparent = false,
        ),
    )
}

object BridgeScripts {
    val liliPixelFastApi = """
# pip install fastapi uvicorn torch diffusers "transformers>=4.56" accelerate pillow
# Запуск в локальной сети (доступно с телефона по Wi-Fi):
# uvicorn lilipixel_server:app --host 0.0.0.0 --port 8000

import base64, io, random
from typing import Optional
import torch
from fastapi import FastAPI
from pydantic import BaseModel
from diffusers import DiffusionPipeline

app = FastAPI(title="LiliPixel-V1-190M Bridge")

DEVICE = "cuda" if torch.cuda.is_available() else ("mps" if torch.backends.mps.is_available() else "cpu")
DTYPE = torch.bfloat16 if DEVICE != "cpu" else torch.float32

pipe = DiffusionPipeline.from_pretrained(
    "Pinkstack/LiliPixel-V1-190M",
    torch_dtype=DTYPE,
    trust_remote_code=True,
).to(DEVICE)

class GenerateRequest(BaseModel):
    prompt: str
    width: int = 32
    height: int = 32
    steps: int = 30
    guidance_scale: float = 3.0
    seed: Optional[int] = None
    batch_size: int = 1
    transparent_background: bool = True
    mode: str = "sprite"
    camera_view: Optional[str] = None
    action: Optional[str] = None
    image_base64: Optional[str] = None
    mask_base64: Optional[str] = None

@app.get("/health")
def health():
    return {"status": "ok", "model": "Pinkstack/LiliPixel-V1-190M", "device": DEVICE}

@app.post("/generate")
def generate(req: GenerateRequest):
    base_seed = req.seed if req.seed is not None else random.randint(0, 2**31 - 1)
    size = req.width if req.width in (16, 32, 64) else 32
    prompt = req.prompt.strip()
    if size <= 32 and req.transparent_background and "transparent background" not in prompt.lower():
        prompt = f"{prompt}, transparent background"

    images_b64 = []
    seeds = []
    for i in range(max(1, min(req.batch_size, 8))):
        cur_seed = base_seed + i
        gen = torch.Generator(device=DEVICE).manual_seed(cur_seed)
        img = pipe(
            prompt=prompt,
            width=size,
            height=size,
            num_inference_steps=req.steps,
            guidance_scale=req.guidance_scale,
            generator=gen,
        ).images[0]
        buf = io.BytesIO()
        img.save(buf, format="PNG")
        images_b64.append(base64.b64encode(buf.getvalue()).decode("ascii"))
        seeds.append(cur_seed)

    return {
        "image_base64": images_b64[0],
        "images": images_b64,
        "seed": base_seed,
        "seeds": seeds,
        "width": size,
        "height": size,
        "model": "LiliPixel-V1-190M",
        "effective_prompt": prompt,
    }
""".trimIndent()

    val ngenSpriteTips = """
1. Установите и запустите NgenSprite на ПК (github.com/cupskeee/NgenSprite).
2. Если подключаетесь через встроенный MCP-сервер:
   выберите протокол «MCP HTTP» и укажите адрес сервера (например, http://192.168.1.50:8081).
3. Если запускаете обёртку FastAPI / REST:
   оставьте «Bridge REST» — SpriteChat отправит POST /generate с полями:
   prompt, width, height, steps, guidance_scale, seed, batch_size, engine, mode (sprite/rotate/animate/tileset/inpaint), camera_view, action, image_base64, mask_base64.
4. Убедитесь, что ПК и телефон в одной Wi-Fi сети, а порт открыт в брандмауэре Windows/macOS/Linux.
5. Узнать локальный IP ПК:
   • Windows: ipconfig (IPv4-адрес)
   • macOS / Linux: hostname -I или ip addr
""".trimIndent()
}
