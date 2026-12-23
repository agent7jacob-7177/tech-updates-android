#!/usr/bin/env python3
"""Pictures for the invented stories of the store screenshots (task 2110).

Model: FLUX.2 [klein] 4B (Apache-2.0) in a local ComfyUI on :8188, 4 steps. Usage: art.py [id ...]
Writes images/<id>.jpg (1200x630, the share picture shape). Prompts and seeds are the ones used.
"""
import io
import json
import pathlib
import sys
import time
import urllib.parse
import urllib.request

from PIL import Image

HOST = "http://127.0.0.1:8188"
HERE = pathlib.Path(__file__).parent
W, H = 1216, 640
END = " No text, no letters, no logos, no people."


def graph(prompt, seed):
    return {
        "1": {"class_type": "UNETLoader", "inputs": {"unet_name": "flux-2-klein-4b.safetensors", "weight_dtype": "default"}},
        "2": {"class_type": "CLIPLoader", "inputs": {"clip_name": "qwen_3_4b_fp4_flux2.safetensors", "type": "flux2"}},
        "3": {"class_type": "VAELoader", "inputs": {"vae_name": "flux2-vae.safetensors"}},
        "4": {"class_type": "CLIPTextEncode", "inputs": {"text": prompt + END, "clip": ["2", 0]}},
        "5": {"class_type": "BasicGuider", "inputs": {"model": ["1", 0], "conditioning": ["4", 0]}},
        "6": {"class_type": "RandomNoise", "inputs": {"noise_seed": seed}},
        "7": {"class_type": "KSamplerSelect", "inputs": {"sampler_name": "euler"}},
        "8": {"class_type": "Flux2Scheduler", "inputs": {"steps": 4, "width": W, "height": H}},
        "9": {"class_type": "EmptyFlux2LatentImage", "inputs": {"width": W, "height": H, "batch_size": 1}},
        "10": {"class_type": "SamplerCustomAdvanced", "inputs": {
            "noise": ["6", 0], "guider": ["5", 0], "sampler": ["7", 0], "sigmas": ["8", 0], "latent_image": ["9", 0]}},
        "11": {"class_type": "VAEDecode", "inputs": {"samples": ["10", 0], "vae": ["3", 0]}},
        "12": {"class_type": "SaveImage", "inputs": {"images": ["11", 0], "filename_prefix": "tu-demo"}},
    }


def get(path):
    return urllib.request.urlopen(HOST + path, timeout=30).read()


def render(prompt, seed):
    body = json.dumps({"prompt": graph(prompt, seed)}).encode()
    request = urllib.request.Request(HOST + "/prompt", body, {"Content-Type": "application/json"})
    pid = json.load(urllib.request.urlopen(request))["prompt_id"]
    for _ in range(300):
        done = json.loads(get("/history/" + pid)).get(pid)
        if done:
            if done["status"]["status_str"] != "success":
                raise SystemExit(json.dumps(done["status"])[:2000])
            return Image.open(io.BytesIO(get("/view?" + urllib.parse.urlencode(done["outputs"]["12"]["images"][0]))))
        time.sleep(1)
    raise SystemExit("timeout")


stories = json.loads((HERE / "stories.json").read_text())["stories"]
for story in stories:
    art = story.get("art")
    if not art or (len(sys.argv) > 1 and story["id"] not in sys.argv[1:]):
        continue
    picture = render(art["prompt"], art["seed"]).convert("RGB")
    left, top = (W - 1200) // 2, (H - 630) // 2
    picture.crop((left, top, left + 1200, top + 630)).save(HERE / "images" / (story["id"] + ".jpg"), quality=86)
    print(story["id"], story["title"], flush=True)
