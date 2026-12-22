# Meu Widget — como gerar o APK

## 1. Subir o projeto no GitHub
1. Entre em github.com e toque em **New repository**. Dê um nome (ex.: `meu-widget`) e crie.
2. Na página do repositório vazio, toque em **uploading an existing file**.
3. Arraste **todo o conteúdo** da pasta do projeto (pastas `app`, `.github` e os arquivos soltos).
   - Se a pasta `.github` não aparecer no seu computador, ative "mostrar arquivos ocultos".
   - Alternativa: use **Add file > Create new file**, digite o nome `.github/workflows/build.yml` e cole o conteúdo do arquivo `build.yml` que vai junto.
4. Toque em **Commit changes**.

## 2. Esperar o GitHub compilar
1. Abra a aba **Actions** do repositório.
2. O fluxo "Gerar APK" começa sozinho. Leva uns 3 a 5 minutos. Quando ficar com ✅ verde, terminou.

## 3. Baixar e instalar
1. Toque no fluxo concluído e role até **Artifacts**.
2. Baixe **MeuWidget-apk** (vem como .zip). Abra o zip no celular e extraia o `app-debug.apk`.
3. Toque no APK. O Android vai pedir para permitir "instalar apps desconhecidos" para o navegador ou gerenciador de arquivos — permita.
4. Para colocar o widget: segure o dedo em um espaço vazio da tela inicial > **Widgets** > **Meu Widget**.

## Como o widget funciona
- Metade esquerda: relógio digital (HH:mm).
- Metade direita: clima (Open-Meteo) e cotação do dólar em reais (AwesomeAPI).
- Os dados são buscados a cada ~5 minutos. O Android pode atrasar isso com a tela bloqueada ou com a economia de bateria ligada.
- Toque na metade direita para atualizar na hora.
- Para trocar a cidade (o padrão é Mauá), abra o app Meu Widget, busque pelo nome e toque na cidade desejada.
- O widget precisa de internet. Sem conexão, mostra os últimos valores guardados.

## Se der erro (❌ vermelho)
Abra o fluxo, copie o texto do erro e me mande.
