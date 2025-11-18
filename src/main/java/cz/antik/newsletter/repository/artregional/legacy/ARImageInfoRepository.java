package cz.antik.newsletter.repository.artregional.legacy;

import org.springframework.data.mongodb.repository.MongoRepository;

import cz.antik.newsletter.model.artregional.legacy.ARImageInfo;

public interface ARImageInfoRepository extends MongoRepository<ARImageInfo, String> {
}