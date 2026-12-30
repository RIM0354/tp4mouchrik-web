package ma.emsi.mouchrik.tp4web.rag;

import dev.langchain4j.data.document.Document;
import dev.langchain4j.data.document.loader.ClassPathDocumentLoader;
import dev.langchain4j.data.document.parser.apache.tika.ApacheTikaDocumentParser;
import dev.langchain4j.data.document.splitter.DocumentSplitters;
import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.embedding.onnx.bgesmallenv15.BgeSmallEnV15EmbeddingModel;
import dev.langchain4j.rag.content.retriever.ContentRetriever;
import dev.langchain4j.rag.content.retriever.EmbeddingStoreContentRetriever;
import dev.langchain4j.store.embedding.EmbeddingStore;
import dev.langchain4j.store.embedding.inmemory.InMemoryEmbeddingStore;
import jakarta.annotation.PostConstruct;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.List;
import java.util.logging.Logger;

/**
 * Phase 1 du RAG, faite une seule fois pour toute l'application (portée application) :
 * les 2 PDF de src/main/resources sont découpés en segments, les embeddings sont calculés
 * et enregistrés dans 2 magasins d'embeddings en mémoire (un par document, pour le routage).
 */
@ApplicationScoped
public class MagasinsEmbeddings {

    public static final String FICHIER_RAG = "rag.pdf";
    public static final String FICHIER_AGENTS = "agentsmcp.pdf";

    private static final Logger LOGGER = Logger.getLogger(MagasinsEmbeddings.class.getName());

    private EmbeddingModel embeddingModel;
    private ContentRetriever retrieverRag;
    private ContentRetriever retrieverAgents;

    @PostConstruct
    void init() {
        embeddingModel = new BgeSmallEnV15EmbeddingModel();
        retrieverRag = creerRetriever(ingerer(FICHIER_RAG));
        retrieverAgents = creerRetriever(ingerer(FICHIER_AGENTS));
    }

    private EmbeddingStore<TextSegment> ingerer(String nomFichier) {
        // Le class loader de l'application Web, pour trouver le fichier dans WEB-INF/classes.
        Document document = ClassPathDocumentLoader.loadDocument(nomFichier,
                new ApacheTikaDocumentParser(), getClass().getClassLoader());
        List<TextSegment> segments = DocumentSplitters.recursive(300, 30).split(document);
        List<Embedding> embeddings = embeddingModel.embedAll(segments).content();
        EmbeddingStore<TextSegment> store = new InMemoryEmbeddingStore<>();
        store.addAll(embeddings, segments);
        LOGGER.info(nomFichier + " : " + segments.size() + " segments enregistrés");
        return store;
    }

    private ContentRetriever creerRetriever(EmbeddingStore<TextSegment> store) {
        return EmbeddingStoreContentRetriever.builder()
                .embeddingStore(store)
                .embeddingModel(embeddingModel)
                .maxResults(2)
                .minScore(0.5)
                .build();
    }

    /** ContentRetriever du support de cours sur le fine-tuning et le RAG. */
    public ContentRetriever getRetrieverRag() {
        return retrieverRag;
    }

    /** ContentRetriever du support de cours sur les agents IA et MCP. */
    public ContentRetriever getRetrieverAgents() {
        return retrieverAgents;
    }
}
