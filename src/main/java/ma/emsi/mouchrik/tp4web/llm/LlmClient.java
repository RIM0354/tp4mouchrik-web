package ma.emsi.mouchrik.tp4web.llm;

import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.memory.ChatMemory;
import dev.langchain4j.memory.chat.MessageWindowChatMemory;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.google.genai.GoogleGenAiChatModel;
import dev.langchain4j.rag.DefaultRetrievalAugmentor;
import dev.langchain4j.rag.RetrievalAugmentor;
import dev.langchain4j.rag.content.retriever.ContentRetriever;
import dev.langchain4j.rag.content.retriever.WebSearchContentRetriever;
import dev.langchain4j.rag.query.transformer.CompressingQueryTransformer;
import dev.langchain4j.service.AiServices;
import dev.langchain4j.web.search.tavily.TavilyWebSearchEngine;
import jakarta.enterprise.context.Dependent;
import jakarta.inject.Inject;
import ma.emsi.mouchrik.tp4web.rag.MagasinsEmbeddings;
import ma.emsi.mouchrik.tp4web.rag.RouteurRag;

import java.io.Serializable;
import java.util.HashMap;
import java.util.Map;

/**
 * Gère l'interface avec l'API du LLM (Gemini), en utilisant LangChain4j, avec du RAG :
 * <ul>
 *   <li>2 fichiers PDF (cours sur le RAG et cours sur les agents et MCP) ;</li>
 *   <li>transformation de la question (test 2) avec un CompressingQueryTransformer ;</li>
 *   <li>routage (test 3) et pas de RAG quand il est inutile (test 4), avec RouteurRag ;</li>
 *   <li>recherche sur le Web avec Tavily (test 5), si la variable d'environnement TAVILY_KEY existe.</li>
 * </ul>
 * De portée dependent : l'instance est supprimée en même temps que le backing bean qui l'utilise.
 */
@Dependent
public class LlmClient implements Serializable {

    private String systemRole;
    private Assistant assistant;
    private ChatMemory chatMemory;
    private RouteurRag routeur;

    /** Magasins d'embeddings, créés une seule fois pour toute l'application. */
    @Inject
    private MagasinsEmbeddings magasins;

    public LlmClient() {
    }

    @jakarta.annotation.PostConstruct
    void init() {
        String cle = System.getenv("GEMINI_KEY");
        if (cle == null) {
            throw new IllegalStateException("La variable d'environnement GEMINI_KEY n'a pas de valeur");
        }
        ChatModel model = GoogleGenAiChatModel.builder()
                .apiKey(cle)
                .modelName("gemini-3.5-flash-lite")
                .temperature(0.3)
                // Logs dans les logs de Payara (server.log)
                .logRequestsAndResponses(true)
                .build();

        Map<ContentRetriever, String> descriptions = new HashMap<>();
        Map<ContentRetriever, String> noms = new HashMap<>();
        descriptions.put(magasins.getRetrieverRag(),
                "Support de cours sur le fine-tuning et le RAG (Retrieval Augmented Generation) : "
                        + "embeddings, bases de données vectorielles, RAG avec LangChain4j.");
        noms.put(magasins.getRetrieverRag(), "cours RAG");
        descriptions.put(magasins.getRetrieverAgents(),
                "Support de cours sur l'IA agentique : agents IA, outils, MCP (Model Context Protocol), "
                        + "A2A et skills.");
        noms.put(magasins.getRetrieverAgents(), "cours agents et MCP");

        String cleTavily = System.getenv("TAVILY_KEY");
        if (cleTavily != null && !cleTavily.isBlank()) {
            ContentRetriever retrieverWeb = WebSearchContentRetriever.builder()
                    .webSearchEngine(TavilyWebSearchEngine.builder().apiKey(cleTavily).build())
                    .build();
            descriptions.put(retrieverWeb,
                    "Recherche sur le Web : actualités, événements récents et informations générales "
                            + "qui ne sont pas dans les supports de cours.");
            noms.put(retrieverWeb, "Web");
        }

        this.routeur = new RouteurRag(model, descriptions, noms);
        RetrievalAugmentor retrievalAugmentor = DefaultRetrievalAugmentor.builder()
                .queryTransformer(new CompressingQueryTransformer(model))
                .queryRouter(routeur)
                .build();

        this.chatMemory = MessageWindowChatMemory.withMaxMessages(20);
        this.assistant = AiServices.builder(Assistant.class)
                .chatModel(model)
                .chatMemory(chatMemory)
                .retrievalAugmentor(retrievalAugmentor)
                .build();
    }

    /**
     * Change le rôle système : la mémoire est vidée (nouveau contexte) puis le rôle
     * y est ajouté comme SystemMessage pour que le LLM en tienne compte.
     */
    public void setSystemRole(String systemRole) {
        this.systemRole = systemRole;
        this.chatMemory.clear();
        this.chatMemory.add(SystemMessage.from(systemRole));
    }

    /**
     * Envoie une question au LLM et retourne sa réponse.
     */
    public String envoyerQuestion(String question) {
        return assistant.chat(question);
    }

    /**
     * Sources utilisées par le RAG pour la dernière question ("pas de RAG" si aucune).
     */
    public String getDerniereRoute() {
        return routeur.getDerniereRoute();
    }
}
