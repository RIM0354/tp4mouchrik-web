package ma.emsi.mouchrik.tp4web.llm;

import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.memory.ChatMemory;
import dev.langchain4j.memory.chat.MessageWindowChatMemory;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.google.genai.GoogleGenAiChatModel;
import dev.langchain4j.rag.DefaultRetrievalAugmentor;
import dev.langchain4j.rag.RetrievalAugmentor;
import dev.langchain4j.rag.query.router.DefaultQueryRouter;
import dev.langchain4j.rag.query.router.QueryRouter;
import dev.langchain4j.rag.query.transformer.CompressingQueryTransformer;
import dev.langchain4j.service.AiServices;
import jakarta.enterprise.context.Dependent;
import jakarta.inject.Inject;
import ma.emsi.mouchrik.tp4web.rag.MagasinsEmbeddings;

import java.io.Serializable;

/**
 * Gère l'interface avec l'API du LLM (Gemini), en utilisant LangChain4j, avec du RAG :
 * <ul>
 *   <li>2 fichiers PDF (cours sur le RAG et cours sur les agents et MCP) ;</li>
 *   <li>transformation de la question (test 2) avec un CompressingQueryTransformer ;</li>
 * </ul>
 * De portée dependent : l'instance est supprimée en même temps que le backing bean qui l'utilise.
 */
@Dependent
public class LlmClient implements Serializable {

    private String systemRole;
    private Assistant assistant;
    private ChatMemory chatMemory;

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

        // Les 2 PDF sont utilisés pour toutes les questions.
        QueryRouter queryRouter = new DefaultQueryRouter(magasins.getRetrieverRag(), magasins.getRetrieverAgents());
        RetrievalAugmentor retrievalAugmentor = DefaultRetrievalAugmentor.builder()
                .queryTransformer(new CompressingQueryTransformer(model))
                .queryRouter(queryRouter)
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
}
