package com.example.data

enum class ServerPresetType(
    val displayName: String,
    val badge: String,
    val repoHint: String,
) {
    SD15_REDMOND(
        displayName = "SD 1.5 + PixelArtRedmond",
        badge = "LoRA • PixArFK",
        repoHint = "artificialguybr/pixelartredmond-1-5v",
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
    SD_WEBUI(
        displayName = "SD WebUI / Forge (A1111)",
        shortName = "SD WebUI",
        description = "POST /sdapi/v1/txt2img (или img2img при прикреплении референса/маски).",
        defaultPath = "/sdapi/v1/txt2img",
        defaultHealthPath = "/sdapi/v1/sd-models",
    ),
    BRIDGE_REST(
        displayName = "SpriteChat Bridge (FastAPI)",
        shortName = "Bridge REST",
        description = "POST /generate → PNG или JSON base64. Подходит для NgenSprite и sd15_redmond_server.py.",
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

enum class SdSampler(val id: String, val label: String) {
    DPM_PP_2M_KARRAS("DPM++ 2M Karras", "DPM++ 2M Karras"),
    EULER_A("Euler a", "Euler a"),
    DDIM("DDIM", "DDIM"),
}

data class GenerationParams(
    val size: Int = 512,
    val steps: Int = 25,
    val guidanceScale: Float = 6.0f,
    val seed: Long? = null,
    val batchSize: Int = 1,
    val transparentBg: Boolean = true,
    val negativePrompt: String = "",
    val engine: String = NgenEngine.AUTO.id,
    val mode: PixelLabMode = PixelLabMode.SPRITE,
    val cameraView: CameraView = CameraView.SIDE,
    val directionsCount: Int = 4,
    val animationAction: AnimationAction = AnimationAction.WALK,
    val animationFrames: Int = 4,
    val tilesetFormat: TilesetFormat = TilesetFormat.SQUARE,
    val loraWeight: Float = 0.8f,
    val autoTriggerWords: Boolean = true,
    val samplerName: String = SdSampler.DPM_PP_2M_KARRAS.id,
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

        if (preset == ServerPresetType.SD15_REDMOND && autoTriggerWords) {
            val lower = result.lowercase()
            if (!lower.contains("pixel art")) {
                result = "$result, pixel art"
            }
            if (!lower.contains("pixarfk")) {
                result = "$result, PixArFK"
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
    val mode: PixelLabMode = PixelLabMode.SPRITE,
    val cameraView: CameraView = CameraView.SIDE,
    val animationAction: AnimationAction = AnimationAction.WALK,
    val tilesetFormat: TilesetFormat = TilesetFormat.SQUARE,
)

object PromptPresets {
    val items = listOf(
        PromptSuggestion(
            label = "Зелье (иконка)",
            prompt = "glowing red health potion bottle with cork stopper, game icon, centered",
            size = 512,
            transparent = true,
        ),
        PromptSuggestion(
            label = "Рыцарь 512×512",
            prompt = "chibi pixel art knight in silver armor holding a sword, white background",
            size = 512,
            transparent = true,
        ),
        PromptSuggestion(
            label = "4 вида (RPG)",
            prompt = "pixel art mage with blue cloak and wooden staff",
            size = 512,
            transparent = true,
            mode = PixelLabMode.ROTATE,
            cameraView = CameraView.TOP_DOWN,
        ),
        PromptSuggestion(
            label = "Ходьба 4 к.",
            prompt = "cute orange cat hero",
            size = 512,
            transparent = true,
            mode = PixelLabMode.ANIMATE,
            animationAction = AnimationAction.WALK,
        ),
        PromptSuggestion(
            label = "Тайл травы",
            prompt = "mossy cobblestone dungeon floor with tiny grass tufts",
            size = 512,
            transparent = false,
            mode = PixelLabMode.TILESET,
            tilesetFormat = TilesetFormat.SQUARE,
        ),
        PromptSuggestion(
            label = "Кибер-город",
            prompt = "rainy neon cyberpunk alley at night with glowing signs on dark blue background",
            size = 512,
            transparent = false,
        ),
    )
}

object BridgeScripts {

    val sd15RedmondFastApi = """
# pip install fastapi uvicorn torch diffusers transformers accelerate peft pillow
# Запуск в локальной сети (доступно с телефона по Wi-Fi):
# uvicorn sd15_redmond_server:app --host 0.0.0.0 --port 7861

import base64, io, random
from typing import Optional
import torch
from fastapi import FastAPI
from pydantic import BaseModel
from diffusers import StableDiffusionPipeline, DPMSolverMultistepScheduler, EulerAncestralDiscreteScheduler, DDIMScheduler

app = FastAPI(title="SD 1.5 + PixelArtRedmond Bridge")

DEVICE = "cuda" if torch.cuda.is_available() else ("mps" if torch.backends.mps.is_available() else "cpu")
DTYPE = torch.float16 if DEVICE != "cpu" else torch.float32

pipe = StableDiffusionPipeline.from_pretrained(
    "stable-diffusion-v1-5/stable-diffusion-v1-5",
    torch_dtype=DTYPE,
    safety_checker=None,
).to(DEVICE)

pipe.load_lora_weights("artificialguybr/pixelartredmond-1-5v-pixel-art-loras-for-sd-1-5")
pipe.scheduler = DPMSolverMultistepScheduler.from_config(pipe.scheduler.config, use_karras_sigmas=True)

class GenerateRequest(BaseModel):
    prompt: str
    negative_prompt: str = "blurry, smooth gradients, 3d render, photo, watermark, text"
    width: int = 512
    height: int = 512
    steps: int = 25
    guidance_scale: float = 6.0
    seed: Optional[int] = None
    batch_size: int = 1
    lora_weight: float = 0.8
    sampler_name: str = "DPM++ 2M Karras"

@app.get("/health")
def health():
    return {"status": "ok", "model": "SD1.5 + PixelArtRedmond", "device": DEVICE}

@app.post("/generate")
def generate(req: GenerateRequest):
    base_seed = req.seed if req.seed is not None else random.randint(0, 2**31 - 1)
    prompt = req.prompt.strip()
    if "pixarfk" not in prompt.lower():
        prompt = f"{prompt}, pixel art, PixArFK"

    if req.sampler_name == "Euler a":
        pipe.scheduler = EulerAncestralDiscreteScheduler.from_config(pipe.scheduler.config)
    elif req.sampler_name == "DDIM":
        pipe.scheduler = DDIMScheduler.from_config(pipe.scheduler.config)
    else:
        pipe.scheduler = DPMSolverMultistepScheduler.from_config(pipe.scheduler.config, use_karras_sigmas=True)

    images_b64, seeds = [], []
    for i in range(max(1, min(req.batch_size, 4))):
        cur_seed = base_seed + i
        gen = torch.Generator(device=DEVICE).manual_seed(cur_seed)
        img = pipe(
            prompt=prompt,
            negative_prompt=req.negative_prompt or None,
            width=max(256, (req.width // 8) * 8),
            height=max(256, (req.height // 8) * 8),
            num_inference_steps=req.steps,
            guidance_scale=req.guidance_scale,
            cross_attention_kwargs={"scale": req.lora_weight},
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
        "model": "SD 1.5 + PixelArtRedmond",
        "effective_prompt": prompt,
    }
""".trimIndent()

    val sd15WebUiTips = """
1. В AUTOMATIC1111 / Forge скачайте LoRA PixelArtRedmond 1.5V в папку models/Lora/.
2. Запустите WebUI с флагами: --api --listen (порт по умолчанию 7860).
3. В SpriteChat выберите профиль «SD 1.5 + PixelArtRedmond» с протоколом «SD WebUI» — приложение само подставит триггеры «pixel art, PixArFK», тег LoRA и сэмплер DPM++ 2M Karras.
4. Рекомендуемые значения: 512×512, 20–30 шагов, CFG 5.0–7.0, LoRA 0.7–1.0.
""".trimIndent()

    val ngenSpriteTips = """
1. Установите и запустите NgenSprite на ПК (github.com/cupskeee/NgenSprite).
2. Если подключаетесь через встроенный MCP-сервер:
   выберите протокол «MCP HTTP» и укажите адрес сервера (например, http://192.168.1.50:8081).
3. Если запускаете обёртку FastAPI / REST:
   оставьте «Bridge REST» — SpriteChat отправит POST /generate с полями:
   prompt, width, height, steps, guidance_scale, seed, batch_size, engine, mode (sprite/rotate/animate/tileset/inpaint), camera_view, action, image_base64, mask_base64, lora_weight, sampler_name.
4. Убедитесь, что ПК и телефон в одной Wi-Fi сети, а порт открыт в брандмауэре Windows/macOS/Linux.
5. Узнать локальный IP ПК:
   • Windows: ipconfig (IPv4-адрес)
   • macOS / Linux: hostname -I или ip addr
""".trimIndent()
}
