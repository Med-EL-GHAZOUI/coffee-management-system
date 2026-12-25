package com.cafe.sync;

import com.cafe.sync.SyncDtos.Push;
import com.cafe.sync.SyncDtos.Result;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/sync")
@RequiredArgsConstructor
public class SyncController {
    private final SyncService sync;

    @PostMapping
    List<Result> push(@Valid @RequestBody Push push) {
        return sync.push(push);
    }
}
