package workshop.recommendation;

import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class RecommendationService {
    public List<Long> recommend(RecommendationController.Request request) {
        // Workshop exercise: use the context and catalog to return up to five ranked product IDs.
        return List.of();
    }
}
