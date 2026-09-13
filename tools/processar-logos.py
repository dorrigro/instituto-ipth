"""Gera as variações de cor do logo usadas pelos temas do IPTH."""

from pathlib import Path

from PIL import Image


PROJECT_ROOT = Path(__file__).resolve().parents[1]
IMAGE_DIR = PROJECT_ROOT / "src" / "main" / "resources" / "static" / "img"


def processar() -> None:
    origem = IMAGE_DIR / "logo-ipth.png"
    src = Image.open(origem).convert("RGBA")
    width, height = src.size
    pixels = src.load()
    max_alpha = max(1, max(pixel[3] for pixel in src.getdata()))

    def colorir(rgb: tuple[int, int, int]) -> Image.Image:
        resultado = Image.new("RGBA", (width, height), (0, 0, 0, 0))
        destino = resultado.load()
        red, green, blue = rgb
        for y in range(height):
            for x in range(width):
                alpha = pixels[x, y][3]
                if alpha < 10:
                    destino[x, y] = (0, 0, 0, 0)
                else:
                    normalizado = min(255, round(alpha * 255.0 / max_alpha))
                    destino[x, y] = (red, green, blue, normalizado)
        return resultado

    colorir((255, 255, 255)).save(
        IMAGE_DIR / "logo-ipth-white.png", "PNG", optimize=True
    )
    colorir((236, 220, 186)).save(
        IMAGE_DIR / "logo-ipth-beige.png", "PNG", optimize=True
    )

    reforcado = Image.new("RGBA", (width, height), (0, 0, 0, 0))
    destino = reforcado.load()
    for y in range(height):
        for x in range(width):
            red, green, blue, alpha = pixels[x, y]
            if alpha < 10:
                destino[x, y] = (0, 0, 0, 0)
            else:
                destino[x, y] = (
                    red,
                    green,
                    blue,
                    min(255, round(alpha * 255.0 / max_alpha)),
                )
    reforcado.save(origem, "PNG", optimize=True)
    print(
        f"Logos gerados em {IMAGE_DIR} "
        f"(alpha máximo original: {max_alpha})"
    )


if __name__ == "__main__":
    processar()
