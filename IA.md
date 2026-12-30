# Utilisation de l'IA pour le TP 4 (partie Web)

Rim Mouchrik, groupe 2 (n° 19).

Pour ce TP, j'ai travaillé avec un assistant IA (Claude, d'Anthropic). Il a écrit une première version
du code à partir de l'énoncé, en reprenant mon application Web du TP 2. J'ai lancé l'application sur mon PC
(Payara, avec ma clé Gemini) et j'ai relevé moi-même les conversations et les logs. Ce fichier résume nos
échanges et ce que j'en ai compris.

## Ce dont on a discuté

### 1. Le projet
- Nouveau projet Jakarta EE 11 (Web application, Web Profile) pour Payara 7, package `ma.emsi.mouchrik.tp4web`.
- Code repris du TP 2 : page JSF `index.xhtml`, CSS, JavaScript, `web.xml`, `Bb`, `LlmClient`, `Assistant`.
- Dépendances ajoutées : parseur Apache Tika, modèle d'embeddings `bge-small-en-v1.5`, Tavily, et
  `slf4j-jdk14` pour voir les logs de LangChain4j dans les logs de Payara.
- Les 2 PDF (`rag.pdf` et `agentsmcp.pdf`, supports de cours du prof) sont dans `src/main/resources` et ne sont
  pas poussés sur GitHub.

### 2. Les fonctionnalités de RAG
- **2 fichiers PDF** : le cours sur le fine-tuning et le RAG, et le cours sur les agents et MCP.
  `MagasinsEmbeddings` (portée application) fait la phase 1 une seule fois, au premier usage, avec un magasin par PDF.
- **Transformation de la question (test 2)** : `CompressingQueryTransformer`.
- **Routage (test 3)** : `LanguageModelQueryRouter` qui choisit entre les 2 cours (et le Web).
- **Pas de RAG (test 4)** : `RouteurRag` demande d'abord au LLM, avec un `PromptTemplate`, si la question a besoin
  des documents. Pour « Bonjour », il n'y a pas de RAG.
- **Recherche sur le Web (test 5)** : Tavily, seulement si la variable d'environnement `TAVILY_KEY` existe.
- La conversation affiche, pour chaque question, les sources utilisées par le RAG.

## Ce que j'ai compris

- **La phase 1 est coûteuse** (découpage et calcul des embeddings de plusieurs centaines de segments). Elle est faite
  une seule fois pour toute l'application, d'où la portée application. Chaque conversation (`LlmClient`, portée
  dependent) garde sa propre mémoire mais partage les magasins d'embeddings.
- **L'ordre des étapes** : la question est d'abord transformée (avec l'historique de la conversation), puis le
  routeur choisit les sources, puis les segments retrouvés sont ajoutés au prompt envoyé au LLM.
- **Le routage coûte des appels au LLM** : chaque question peut faire jusqu'à 4 appels (transformation, « RAG ou pas »,
  choix de la source, réponse). Un petit modèle local pourrait faire ces décisions simples.
- **Le class loader** : dans Payara, les fichiers de `src/main/resources` sont dans `WEB-INF/classes` ; on passe
  le class loader de l'application à `ClassPathDocumentLoader` pour les trouver.
