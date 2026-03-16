package tech.suchkov.elasticexample.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tech.suchkov.elasticexample.entity.MovieEntity;
import tech.suchkov.elasticexample.entity.MovieDoc;
import tech.suchkov.elasticexample.repository.MovieElasticsearchRepository;
import tech.suchkov.elasticexample.repository.MovieRepository;

import java.util.List;

@Service
public class MovieIndexingService {

    @Autowired
    private MovieRepository movieRepository;

    @Autowired
    private MovieElasticsearchRepository movieElasticsearchRepository;

    @Transactional(readOnly = true)
    public void reindexAllMovies() {
        List<MovieEntity> movieEntities = movieRepository.findAll();

        movieElasticsearchRepository.saveAll(
                movieEntities.stream().map(
                        movieEntity -> new MovieDoc(
                                movieEntity.getId(),
                                movieEntity.getMovie(),
                                movieEntity.getOverview()
                        )
                ).toList()
        );
    }
}
