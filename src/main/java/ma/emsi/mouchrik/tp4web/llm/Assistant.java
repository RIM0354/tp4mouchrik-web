package ma.emsi.mouchrik.tp4web.llm;

/**
 * Service IA : interactions de l'application avec le LLM.
 * L'implémentation est fournie par LangChain4j (classe AiServices).
 */
public interface Assistant {

    /**
     * Envoie une question (prompt) au LLM et retourne sa réponse.
     */
    String chat(String prompt);
}
