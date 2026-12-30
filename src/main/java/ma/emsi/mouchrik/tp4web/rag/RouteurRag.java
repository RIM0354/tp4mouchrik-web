package ma.emsi.mouchrik.tp4web.rag;

import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.input.PromptTemplate;
import dev.langchain4j.rag.content.retriever.ContentRetriever;
import dev.langchain4j.rag.query.Query;
import dev.langchain4j.rag.query.router.LanguageModelQueryRouter;
import dev.langchain4j.rag.query.router.QueryRouter;

import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * QueryRouter qui combine 2 fonctionnalités des tests :
 * <ul>
 *   <li>Pas de RAG (test 4) : le LLM dit d'abord si la question a besoin des documents ou du Web.
 *   S'il répond "non" (par exemple pour "Bonjour"), aucun ContentRetriever n'est retourné.</li>
 *   <li>Routage (test 3) : sinon, un LanguageModelQueryRouter choisit la ou les sources
 *   (cours sur le RAG, cours sur les agents et MCP, et recherche Web si une clé Tavily est disponible).</li>
 * </ul>
 * La décision prise pour la dernière question est gardée pour l'afficher dans la page.
 */
public class RouteurRag implements QueryRouter {

    private static final PromptTemplate TEMPLATE_PAS_DE_RAG = PromptTemplate.from("""
            Est-ce que la requête '{{requete}}' porte sur l'IA (LLM, fine-tuning, RAG, agents, MCP...) \
            ou demande une information qu'il faudrait chercher dans des documents ou sur le Web ? \
            Réponds seulement par 'oui', 'non' ou 'peut-être'.""");

    private final ChatModel chatModel;
    private final QueryRouter routeurSources;
    /** Nom de chaque source, pour l'affichage. */
    private final Map<ContentRetriever, String> noms;
    private String derniereRoute = "";

    /**
     * @param chatModel    modèle utilisé pour les décisions.
     * @param descriptions description de chaque source, lue par le LLM.
     * @param noms         nom court de chaque source, pour l'affichage.
     */
    public RouteurRag(ChatModel chatModel, Map<ContentRetriever, String> descriptions,
                      Map<ContentRetriever, String> noms) {
        this.chatModel = chatModel;
        this.routeurSources = new LanguageModelQueryRouter(chatModel, descriptions);
        this.noms = noms;
    }

    @Override
    public Collection<ContentRetriever> route(Query query) {
        String prompt = TEMPLATE_PAS_DE_RAG.apply(Map.of("requete", query.text())).text();
        String reponse = chatModel.chat(prompt).strip().toLowerCase();
        if (reponse.startsWith("non")) {
            derniereRoute = "pas de RAG";
            return Collections.emptyList();
        }
        Collection<ContentRetriever> retrievers = routeurSources.route(query);
        derniereRoute = retrievers.isEmpty() ? "aucune source choisie"
                : retrievers.stream().map(noms::get).collect(Collectors.joining(", "));
        return retrievers;
    }

    public String getDerniereRoute() {
        return derniereRoute;
    }
}
