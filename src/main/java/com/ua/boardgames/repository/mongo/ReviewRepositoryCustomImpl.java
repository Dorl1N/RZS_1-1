package com.ua.boardgames.repository.mongo;

import com.ua.boardgames.domain.Reply;
import com.ua.boardgames.domain.Review;
import org.bson.types.ObjectId;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;

public class ReviewRepositoryCustomImpl implements ReviewRepositoryCustom {

    private final MongoTemplate mongo;

    public ReviewRepositoryCustomImpl(MongoTemplate mongo) {
        this.mongo = mongo;
    }

    @Override
    public boolean pushReply(String reviewId, Reply reply) {
        if (!ObjectId.isValid(reviewId)) {
            return false;   // не схоже на _id, такого документа точно немає
        }
        return mongo.updateFirst(
                Query.query(Criteria.where("_id").is(new ObjectId(reviewId))),
                new Update().push("replies", reply),
                Review.class).getMatchedCount() > 0;
    }
}
