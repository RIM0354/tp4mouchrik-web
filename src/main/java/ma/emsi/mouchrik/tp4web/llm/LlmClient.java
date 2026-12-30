package ma.emsi.mouchrik.tp4web.llm;

import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.memory.ChatMemory;
import dev.langchain4j.memory.chat.MessageWindowChatMemory;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.google.genai.GoogleGenAiChatModel;
import dev.langchain4j.service.AiServices;
import jakarta.enterprise.context.Dependent;

import java.io.Serializable;

/**
 * Gère l'interface avec l'API du LLM (Gemini), en utilisant LangChain4j.
 * De portée dependent : l'instance est supprimée en même temps que le backing bean qui l'utilise.
 */
@Dependent
public class LlmClient implements Serializable {

    /**
     * Rôle système choisi par l'utilisateur pour l'assistant IA.
     */
    private String systemRole;
    /**
     * Assistant IA, implémenté par LangChain4j.
     */
    private Assistant assistant;
    /**
     * Mémoire de la conversation (l'API du LLM est sans état).
     */
    private ChatMemory chatMemory;

    public LlmClient() {
        // Récupère la clé secrète pour travailler avec l'API du LLM, mise dans une variable d'environnement
        String cle = System.getenv("GEMINI_KEY");
        if (cle == null) {
            throw new IllegalStateException("La variable d'environnement GEMINI_KEY n'a pas de valeur");
        }
        // gemini-2.5-flash n'est plus disponible pour les nouveaux utilisateurs (erreur 404),
        // d'où le choix de gemini-3.5-flash-lite.
        ChatModel model = GoogleGenAiChatModel.builder()
                .apiKey(cle)
                .modelName("gemini-3.5-flash-lite")
                .build();

        this.chatMemory = MessageWindowChatMemory.withMaxMessages(20);
        this.assistant = AiServices.builder(Assistant.class)
                .chatModel(model)
                .chatMemory(chatMemory)
                .build();
    }

    /**
     * Change le rôle système : la mémoire est vidée (nouveau contexte) puis le rôle
     * y est ajouté comme SystemMessage pour que le LLM en tienne compte.
     *
     * @param systemRole le rôle système choisi dans la page JSF.
     */
    public void setSystemRole(String systemRole) {
        this.systemRole = systemRole;
        this.chatMemory.clear();
        this.chatMemory.add(SystemMessage.from(systemRole));
    }

    /**
     * Envoie une question au LLM et retourne sa réponse.
     *
     * @param question la question de l'utilisateur.
     * @return la réponse du LLM.
     */
    public String envoyerQuestion(String question) {
        return assistant.chat(question);
    }
}
