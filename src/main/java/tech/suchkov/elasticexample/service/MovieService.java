package tech.suchkov.elasticexample.service;

import co.elastic.clients.elasticsearch._types.SortOrder;
import co.elastic.clients.json.JsonData;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.elasticsearch.client.elc.NativeQuery;
import org.springframework.data.elasticsearch.core.ElasticsearchOperations;
import org.springframework.data.elasticsearch.core.SearchHit;
import org.springframework.data.elasticsearch.core.SearchHits;
import org.springframework.data.elasticsearch.core.query.Query;
import org.springframework.stereotype.Service;
import tech.suchkov.elasticexample.entity.MovieEntity;
import tech.suchkov.elasticexample.entity.MovieDoc;
import tech.suchkov.elasticexample.repository.MovieElasticsearchRepository;
import tech.suchkov.elasticexample.repository.MovieRepository;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static java.util.Comparator.comparingInt;

@RequiredArgsConstructor
@Service
public class MovieService {

    private final MovieRepository movieRepository;
    private final ElasticsearchOperations elasticsearchOperations;

    @Autowired
    private MovieElasticsearchRepository movieElasticsearchRepository;



    public Page<MovieDoc> fuzzySearch(String text,Pageable page){
        // Ищет фильмы по названию с “опечатками”

        NativeQuery query = NativeQuery.builder()
                .withQuery(q -> q
                        .match(m -> m
                                .field("movie")
                                .query(text)
                                .fuzziness("AUTO")
                        )
                )
                .withPageable(page)
                .build();

        SearchHits<MovieDoc> hits = elasticsearchOperations.search(query, MovieDoc.class);

        List<MovieDoc> content = hits.stream()
                .map(SearchHit::getContent)
                .toList();

        return new PageImpl<>(content,page, hits.getTotalHits());
    }

    /* ----------------------------------------------------------------- */


    public List<MovieDoc> getRecentMovies() {
        // Достает из Elasticsearch недавно вышедшие фильмы

        Query query = NativeQuery.builder()
                .withFilter(f -> f.range(r -> r
                        .field("releaseDate")
                        .gte(JsonData.of("now-30d/d"))
                ))
                .withSort(s -> s.field(f -> f
                        .field("releaseDate")
                        .order(SortOrder.Desc)
                ))
                .build();

        SearchHits<MovieDoc> search =
                elasticsearchOperations.search(query, MovieDoc.class);

        return search.stream()
                .map(SearchHit::getContent)
                .toList();
    }


    /* ----------------------------------------------------------------- */


    public Page<MovieEntity> searchMovies(String query, int page, int size) {

        var pageable = PageRequest.of(page, size);
        return movieRepository.searchByQuery(query, pageable);
    }



    public Page<MovieEntity> searchMoviesViaElastic(String searchText, int page, int size) {
        // Ищет фильмы в Elasticsearch → потом достаёт их из БД → возвращает

        if (searchText == null || searchText.isBlank()) {
            return Page.empty();
        }


        Pageable pageable = PageRequest.of(page, size);
        Page<MovieDoc> searchResults = movieElasticsearchRepository.searchByQuery(searchText, pageable);

        Map<Long, Integer> idsMap = new HashMap<>();
        List<MovieDoc> movieDocs = searchResults.getContent();
        for (int i = 0; i < movieDocs.size(); i++) {
            idsMap.put(movieDocs.get(i).getId(), i);
        }

        Set<Long> ids = idsMap.keySet();

        List<MovieEntity> moviesFromDb = movieRepository.findAllById(ids);
        moviesFromDb.sort(comparingInt(movieEntity -> idsMap.get(movieEntity.getId())));

        return new PageImpl<>(moviesFromDb, pageable, searchResults.getTotalElements());
    }
}