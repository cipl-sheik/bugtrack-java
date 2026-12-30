package com.ciplnew.bugtracking.spring.boot.jakarta.otelnoagentintegrationtest

import com.ciplnew.bugtracking.BugTrack
import com.ciplnew.bugtracking.metrics.MetricsUnit
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/metric/")
open class MetricController {
  @GetMapping("count")
  open fun count(): String {
    BugTrack.setAttribute("user.type", "admin")
    BugTrack.setAttribute("feature.version", 2)
    BugTrack.metrics().count("countMetric")
    return "count metric increased"
  }

  @GetMapping("gauge/{value}")
  open fun gauge(@PathVariable("value") value: Long): String {
    BugTrack.metrics().gauge("memory.free", value.toDouble(), MetricsUnit.Information.BYTE)
    return "gauge metric tracked"
  }

  @GetMapping("distribution/{value}")
  open fun distribution(@PathVariable("value") value: Long): String {
    BugTrack.metrics()
      .distribution("distributionMetric", value.toDouble(), MetricsUnit.Duration.MILLISECOND)
    return "distribution metric tracked"
  }
}
