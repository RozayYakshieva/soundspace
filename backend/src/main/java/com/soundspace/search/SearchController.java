package com.soundspace.search;

import com.soundspace.common.ICurrentUser;
import com.soundspace.library.TrackResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/search")
class SearchController {

    private final SearchService search;
    private final ICurrentUser currentUser;

    SearchController(SearchService search, ICurrentUser currentUser) {
        this.search = search;
        this.currentUser = currentUser;
    }

    // Нет подходящих треков или пустой запрос: 200 и пустой список
    @GetMapping
    List<TrackResponse> search(@RequestParam(value = "q", required = false) String query) {
        return search.search(currentUser.userId(), query).stream().map(TrackResponse::from).toList();
    }
}
