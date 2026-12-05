# Gera src/marca.ts com a logo do SisBac em tamanho de painel, a partir dos arquivos originais do app
# (mobile/src/assets). Recorta a área visível (transparência), redimensiona e embute os PNGs em base64,
# para o Worker servi-los sem depender de arquivos estáticos. Rode de novo se a logo mudar:
#   powershell -ExecutionPolicy Bypass -File scripts/gerar-marca.ps1
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Drawing
Add-Type -ReferencedAssemblies System.Drawing -TypeDefinition @'
using System;
using System.Drawing;
using System.Drawing.Imaging;
using System.Runtime.InteropServices;
public static class Recorte {
  // Menor retângulo com pixels de alfa acima do limite.
  public static Rectangle AreaVisivel(Bitmap imagem, byte limite) {
    var dados = imagem.LockBits(new Rectangle(0, 0, imagem.Width, imagem.Height), ImageLockMode.ReadOnly,
      PixelFormat.Format32bppArgb);
    var bytes = new byte[dados.Stride * imagem.Height];
    Marshal.Copy(dados.Scan0, bytes, 0, bytes.Length);
    imagem.UnlockBits(dados);
    int x0 = imagem.Width, y0 = imagem.Height, x1 = -1, y1 = -1;
    for (int y = 0; y < imagem.Height; y++)
      for (int x = 0; x < imagem.Width; x++)
        if (bytes[y * dados.Stride + x * 4 + 3] > limite) {
          if (x < x0) x0 = x; if (x > x1) x1 = x; if (y < y0) y0 = y; if (y > y1) y1 = y;
        }
    return new Rectangle(x0, y0, x1 - x0 + 1, y1 - y0 + 1);
  }
}
'@

$raiz = Split-Path -Parent $PSScriptRoot
$origem = Join-Path (Split-Path -Parent $raiz) 'mobile\src\assets'

function ConverterPara-Base64([string] $arquivo, [int] $altura) {
  $imagem = [System.Drawing.Bitmap]::FromFile((Join-Path $origem $arquivo))
  try {
    $area = [Recorte]::AreaVisivel($imagem, 24)
    $largura = [int][Math]::Round($area.Width * $altura / $area.Height)
    $saida = New-Object System.Drawing.Bitmap($largura, $altura, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
    $grafico = [System.Drawing.Graphics]::FromImage($saida)
    $grafico.InterpolationMode = [System.Drawing.Drawing2D.InterpolationMode]::HighQualityBicubic
    $grafico.PixelOffsetMode = [System.Drawing.Drawing2D.PixelOffsetMode]::HighQuality
    $grafico.SmoothingMode = [System.Drawing.Drawing2D.SmoothingMode]::HighQuality
    $grafico.CompositingQuality = [System.Drawing.Drawing2D.CompositingQuality]::HighQuality
    $grafico.DrawImage($imagem, (New-Object System.Drawing.Rectangle(0, 0, $largura, $altura)), $area,
      [System.Drawing.GraphicsUnit]::Pixel)
    $grafico.Dispose()
    $memoria = New-Object System.IO.MemoryStream
    $saida.Save($memoria, [System.Drawing.Imaging.ImageFormat]::Png)
    $saida.Dispose()
    Write-Host ("{0}: recorte {1}, saída {2}x{3}, {4} bytes" -f $arquivo, $area, $largura, $altura, $memoria.Length)
    return [Convert]::ToBase64String($memoria.ToArray())
  } finally {
    $imagem.Dispose()
  }
}

# Alturas em dobro do tamanho exibido no painel, para telas de alta densidade.
$simbolo = ConverterPara-Base64 'logo_sb_sem_fundo.png' 128
$nome = ConverterPara-Base64 'texto_logo_sem_fundo.png' 64

$conteudo = @"
// Arquivo gerado por scripts/gerar-marca.ps1 a partir de mobile/src/assets. Não edite à mão.

/** Símbolo do SisBac (PNG com transparência), usado no cabeçalho e como ícone da aba. */
export const SIMBOLO_PNG = '$simbolo';

/** Logotipo "SisBac" em texto (PNG com transparência). */
export const NOME_PNG = '$nome';
"@
[System.IO.File]::WriteAllText((Join-Path $raiz 'src\marca.ts'), $conteudo + "`n", (New-Object System.Text.UTF8Encoding($false)))
Write-Host 'src/marca.ts atualizado.'
