package cz.antik.newsletter.repository.artregional.legacy;

import cz.antik.newsletter.model.artregional.legacy.ARImageInfo;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface ARImageInfoRepository extends MongoRepository<ARImageInfo, String> {
}
