# Solomus — caderno literário de palavras

Aplicativo Android, nativo e offline, para recolher, catalogar e contemplar palavras encontradas em diferentes idiomas — como o caderno de um escritor, viajante ou naturalista que percorre o mundo recolhendo palavras.

O nome homenageia **Dionysios Solomos**, poeta grego evocado em *Eternidade e Um Dia* (1998), de **Theo Angelopoulos**: a imagem de um poeta que percorre povoados recolhendo palavras é a filosofia do app.

<p>
<img src="docs/screenshots/01_home.jpg" width="24%"> <img src="docs/screenshots/04_ficha.jpg" width="24%">
<img src="docs/screenshots/02_biblioteca_lista.jpg" width="24%"> <img src="docs/screenshots/07_palavra_do_dia.jpg" width="24%">
</p>
<p>
<img src="docs/screenshots/01d_home_kraft.jpg" width="24%"> <img src="docs/screenshots/04c_ficha_viagem.jpg" width="24%">
<img src="docs/screenshots/03_biblioteca_grade.jpg" width="24%"> <img src="docs/screenshots/01c_home_noturno.jpg" width="24%">
</p>
<p><img src="docs/screenshots/19_definicao_formatada.jpg" width="24%"> <img src="docs/screenshots/20_editor_formatacao.jpg" width="24%"></p>
<p><img src="docs/screenshots/15_widgets.jpg" width="32%"> <img src="docs/screenshots/16_cartao.jpg" width="30%"> <img src="docs/screenshots/17_ficha_p1.jpg" width="30%"></p>

<p><img src="docs/screenshots/21_ficha_com_imagem.jpg" width="24%"> <img src="docs/screenshots/05_colecoes.jpg" width="24%"> <img src="docs/screenshots/22_capas.jpg" width="24%"></p>
<p><img src="docs/screenshots/31_organizar_categorias.jpg" width="24%"> <img src="docs/screenshots/30_organizar_idiomas.jpg" width="24%"> <img src="docs/screenshots/34_ficha_arabe.jpg" width="24%"> <img src="docs/screenshots/13_sobre.jpg" width="24%"></p>
<p><img src="docs/screenshots/24_livro_p1.jpg" width="19%"> <img src="docs/screenshots/24_livro_p2.jpg" width="19%"> <img src="docs/screenshots/24_livro_p3.jpg" width="19%"> <img src="docs/screenshots/24_livro_p6.jpg" width="19%"></p>

## Linguagem visual

- **Páginas de caderno**: folha lisa, pontilhada, pautada ou quadriculada, com margem dupla de lápis; fichas de arquivo com filete no topo, presas com fita adesiva de papel; bilhetes manuscritos colados; carimbo postal com a data da recolha; sumário com pontilhado de guia; fitilho marcador na navegação.
- **Tipografia**: Cormorant Garamond (palavras), EB Garamond (leitura), Inter (rótulos), JetBrains Mono (IPA) e **Caveat** para anotações à mão (datas, números de catálogo, notas pessoais) — desativável.
- **Ilustrações** (`tools/illustrations.py`): gravuras geradas em duas camadas — traço de pena com espessura variável e hachura, e aguada de aquarela levemente desalinhada — tingidas com as cores do tema: ramo, samambaia, ginkgo, flor do campo, dente-de-leão, oliveira, mariposa, pena de escrever, rosa dos ventos.
- **Temas** (9): Caderno (padrão), Herbário, Papel antigo, Oliva, Terracota, Editorial, Kraft, Viagem e Noturno; estilos de cartão Ficha, Folha, Cartão e Mínimo.
- **Idiomas sem bandeiras**: bandeiras representam Estados, não línguas (latim, grego antigo, línguas indígenas, línguas de muitos países). Cada idioma recebe um selo tipográfico com o código ISO 639 e o **endônimo** — o nome da língua nela mesma (Deutsch, 日本語, Ελληνικά, Latina).

## Arquitetura

| Camada | Tecnologia | Pacote |
|---|---|---|
| Interface | Jetpack Compose + Material 3 (tematizado), Navigation Compose | `ui/` |
| Estado | ViewModels + `StateFlow` (combinação reativa de fluxos do Room/DataStore) | `ui/*` |
| Domínio (puro, testável) | busca/filtros, palavra do dia, rotação do widget | `domain/` |
| Persistência | Room (SQLite, chaves estrangeiras com `CASCADE`/`SET NULL`), DataStore Preferences | `data/` |
| Widgets | `AppWidgetProvider` + RemoteViews (XML), WorkManager, `BOOT_COMPLETED` | `widget/` |
| Pronúncia | `TextToSpeech` nativo | `tts/` |
| Compartilhamento | Intents `SEND` / `PROCESS_TEXT`, cartões renderizados com `Canvas`, `FileProvider` | `share/` |
| Backup | kotlinx.serialization (JSON), CSV RFC 4180, Storage Access Framework | `data/backup/` |

Injeção de dependências manual (`AppContainer` em `SolomusApp.kt`), um único módulo com pacotes por camada. Sem permissão de internet: o app funciona inteiramente offline.

**Por que RemoteViews e não Glance?** O Glance só oferece `FontFamily.Serif` genérica. Com RemoteViews em XML, os widgets usam a própria Cormorant Garamond (`android:fontFamily="@font/…"`), autoajuste de tamanho (`autoSizeTextType`) e ilustrações vetoriais tingidas — essenciais para a identidade visual.

### Modelo de dados (Room, `app/schemas/`)

- `words` — palavra, idioma (FK → `languages`, `SET NULL`), grafia original, transliteração, IPA, definição, tradução, observação, exemplo, frase original, fonte, datas, favorita, `uid` estável para backups.
- `languages` — 10 idiomas iniciais + idiomas do usuário (com código BCP-47 para a voz).
- `categories` + `word_categories` — categorias com cor, símbolo e ordem opcionais; geridas pela pessoa (não somem quando ficam sem palavras).
- `collections` + `word_collections` — coleções com cor, símbolo e ordem dos capítulos; muitos-para-muitos.
- `word_relations` — relação não direcionada (gravada com `a < b`, índice único) com tipo e nota.
- `relation_types` — os seis tipos iniciais (renomeáveis) e os criados pela pessoa.
- `daily_words` — histórico da palavra do dia (um registro por data).
- `widget_configs` — configuração e estado de rotação de cada widget.

Todas as associações usam chaves estrangeiras com `CASCADE`: excluir uma palavra ou coleção nunca deixa registros órfãos.

## Funcionalidades

- **Início**: capa editorial com inscrição do dia, palavra em destaque (sorteável), contagem, recém-colhidas, capítulos.
- **Biblioteca**: lista editorial (com cabeçalhos por letra na ordem alfabética) e grade de cartões; busca local sem acentos/maiúsculas em palavra, grafia, definição, tradução, anotação, exemplo e fonte; filtros por idioma, categoria, coleção, favoritas e recentes; ordenação recente/antiga/alfabética/aleatória.
- **Definição formatada**: negrito, itálico, sublinhado, marca-texto, cinco cores de tinta, listas numeradas (acepções) e com marcadores, limpar formatação; pré-visualização ao vivo e modo “ler”. Guardada como marcação leve legível (`**negrito**`, `==marca==`, `{terracota:cor}`, `1.`), sem migração de banco.
- **Apresentação das palavras**: o título é sempre a escrita original (μετάνοια, 木漏れ日); logo abaixo, idioma e transliteração (Grego · metanoia). Regra única em `WordDisplay`, usada na biblioteca, fichas, widgets, cartões e PDFs.
- **Imagens**: uma fotografia ou ilustração opcional por palavra (seletor de fotos do Android, sem permissões). Rotação EXIF corrigida, até 2048 px no lado maior, proporção preservada. Duas molduras: **Polaroid** (fotos, legenda à mão) e **Prancha** (ilustrações, legenda “fig.”).
- **Coleções**: 29 cores em quatro famílias (tintas, terrosos, naturais, pastéis), 26 símbolos, capa de capítulo em tecido com etiqueta, estante de capas e prévia ao vivo no editor.
- **Cadastro rápido** (só a palavra, idioma opcional) e **ficha completa** com todos os campos opcionais, categorias, coleções, novos idiomas, aviso de duplicata.
- **Ficha**: só os campos preenchidos; pronúncia; favoritar; editar; excluir com confirmação; compartilhar; coleções; relações manuais; “palavras próximas” sugeridas localmente; etiqueta de espécime de herbário.
- **Coleções** como capítulos (numeração romana, cor, símbolo, descrição, data, contagem); compartilhar como texto; contemplar uma coleção.
- **Palavra do dia** estável no dia, persistida, que percorre toda a biblioteca antes de repetir; navegação pelos dias anteriores.
- **Modo contemplativo**: uma palavra por tela, anterior/próxima, ordem aleatória/sequencial, filtros por idioma/coleção, definição opcional.
- **Estatísticas** discretas: totais, por idioma, categorias, favoritas, evolução mensal, primeira palavra.
- **Compartilhamento**: receber texto de qualquer app (menu Compartilhar e menu de seleção de texto “Guardar no Solomus”). Enviar: **cartão em imagem** conciso (palavra, idioma, grafia e um significado breve), **ficha completa em PDF** (A5, todas as informações, paginação automática, registro e carimbo), catálogo de uma coleção em PDF, ou texto.
- **PDFs como livro**: catálogo de uma coleção (capa, sumário com páginas, verbetes, pranchas) e **livro de todas as coleções** (capa com título, subtítulo e assinatura; sumário geral; cada coleção como capítulo; pranchas de fotografias; colofão; tema à escolha). Composição em duas passagens para o sumário apontar as páginas reais.
- **Dados**: o backup leva também categorias (com cor, símbolo e ordem), tipos de relação, ordem dos idiomas e capítulos e as preferências do app (restauradas só se a pessoa marcar). Formato com `version` (versão mínima do leitor) e `revision` (acréscimos compatíveis): arquivos antigos continuam legíveis, e versões antigas do app leem os novos ignorando os campos que não conhecem. **Backup completo .zip com imagens** (backup.json + images/, com SHA-256 por imagem, verificação na restauração, proteção contra caminhos maliciosos, imagens ausentes ou corrompidas não impedem a restauração); JSON somente texto; CSV; importar com pré-visualização, detecção de duplicatas e escolha entre mesclar (mantendo / atualizando) ou substituir; tudo em uma transação; cópia de segurança automática antes de substituir, restaurável na própria tela.
- **Organizar a biblioteca** (Ajustes → Biblioteca): idiomas, categorias, capítulos e tipos de relação — criar, renomear, reordenar e excluir. Renomear não desfaz vínculos; excluir nunca apaga palavras (idiomas e tipos de relação pedem para onde levar as palavras/relações; nome repetido de categoria oferece mesclar).
- **Temas**: Herbário, Papel antigo, Oliva, Terracota, Editorial, Noturno; modo claro/escuro; três tipografias; três estilos de cartão; textura de papel e ornamentos opcionais.

### Widgets

Quatro widgets compactos no seletor do Android: **Palavra isolada** (2×1, só a palavra), **Palavra editorial** (3×1, margem de caderno, idioma e grafia), **Coleção rotativa** (3×1) e **Orgânico ilustrado** (2×2, gravura em tinta e aguada). Cada instância tem sua configuração: modelo, tema (os seis + dois transparentes), intervalo (30 min a 24 h), ordem aleatória/sequencial, só favoritas, coleção, idioma, numeração e botão de avanço.

- Troca automática via `PeriodicWorkRequest` por widget (o WorkManager persiste e restaura após reinicializar); `updatePeriodMillis` como reserva; a decisão de avançar é baseada em tempo e idempotente.
- `WidgetBootReceiver` redesenha após reinicialização, atualização do app e mudança de fuso.
- Toque abre a ficha; seta avança manualmente; biblioteca vazia ou filtro sem resultados mostram mensagem e atalho.
- Redimensionáveis; no Android 12+ o launcher escolhe entre variante compacta e completa.

## Testes

```bash
./gradlew :app:testDebugUnitTest   # 124 testes (JVM + Robolectric)
./gradlew :app:lintDebug
./gradlew :app:recordRoborazziDebug --tests '*ScreenshotTest*'   # capturas em app/build/outputs/roborazzi
```

Cobrem: seleção da palavra do dia, rotação do widget, busca/filtros/ordenação, saneamento e ida-e-volta de backup, CSV, repositório (cadastro, edição, exclusão em cascata, relações, idiomas Unicode), persistência após reabrir o banco e as preferências, backup/restauração/mesclagem/arquivo inválido/cópia de segurança, migrações 1→2→3, organização (renomear/excluir/mesclar/reatribuir), backup v3 e compatibilidade com arquivos 1.0, zip inválido/truncado, restauração interrompida no meio (biblioteca intacta em todos os modos), biblioteca de 3.000 palavras, árabe (RTL, busca sem harakat), e widgets com `AppWidgetManager` simulado (estado vazio, só a palavra, avanço, filtros, agendamento do WorkManager, execução do worker, limpeza ao remover, inflação de todos os estilos × temas).

## Compilar e instalar

Requisitos: JDK 17+ e Android SDK (plataforma 35, build-tools 35).

```bash
echo "sdk.dir=/caminho/para/android-sdk" > local.properties
./gradlew :app:assembleRelease      # app/build/outputs/apk/release/app-release.apk
adb install app/build/outputs/apk/release/app-release.apk
```

Sem as propriedades `SOLOMUS_STORE_FILE`, `SOLOMUS_STORE_PASSWORD`, `SOLOMUS_KEY_ALIAS`, `SOLOMUS_KEY_PASSWORD`, o release é assinado com a chave de depuração. O build de depuração usa o id `com.solomus.app.debug` e pode ser instalado ao lado do release.

As ilustrações são geradas por `tools/illustrations.py` (`python3 tools/illustrations.py app/src/main/res/drawable`).

## Créditos

Fontes Cormorant Garamond, EB Garamond, Inter, JetBrains Mono e Caveat, sob a SIL Open Font License 1.1 (licenças em `app/src/main/assets/licenses/`).
