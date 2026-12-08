package com.certtracker.service;

import org.springframework.stereotype.Service;

import software.amazon.awssdk.services.cloudwatch.CloudWatchClient;
import software.amazon.awssdk.services.cloudwatch.model.*;

import java.time.Instant;
import java.util.List;

@Service
public class CloudWatchService {

    private final CloudWatchClient cloudWatchClient;

    private static final String IMAGE_ID
            = "ami-09a2f74ce8538e414";

    private static final String INSTANCE_TYPE
            = "t3.micro";

    public CloudWatchService(CloudWatchClient cloudWatchClient) {
        this.cloudWatchClient = cloudWatchClient;
    }

    private Double getMetric(
            String namespace,
            String metricName,
            List<Dimension> dimensions) {

        try {
            Instant endTime = Instant.now();
            Instant startTime = endTime.minusSeconds(900);

            GetMetricStatisticsRequest request
                    = GetMetricStatisticsRequest.builder()
                            .namespace(namespace)
                            .metricName(metricName)
                            .dimensions(dimensions)
                            .startTime(startTime)
                            .endTime(endTime)
                            .period(300)
                            .statistics(Statistic.AVERAGE)
                            .build();

            GetMetricStatisticsResponse response
                    = cloudWatchClient.getMetricStatistics(request);

            List<Datapoint> points = response.datapoints();

            if (points.isEmpty()) {
                return null;
            }

            return points.stream()
                    .max((a, b)
                            -> a.timestamp().compareTo(b.timestamp()))
                    .get()
                    .average();
        } catch (Exception e) {
            // CloudWatch is optional; fail gracefully so metric collection
            // continues (callers treat null as "no data available").
            System.out.println("CLOUDWATCH METRIC UNAVAILABLE: " + metricName + " -> " + e.getMessage());
            return null;
        }
    }

    private Dimension dimension(String name, String value) {
        return Dimension.builder()
                .name(name)
                .value(value)
                .build();
    }

    public Double getCpuUsage(String instanceId) {

        return getMetric(
                "AWS/EC2",
                "CPUUtilization",
                List.of(
                        dimension("InstanceId", instanceId)
                )
        );
    }

    public Double getMemoryUsage(String instanceId) {

        return getMetric(
                "CWAgent",
                "mem_used_percent",
                List.of(
                        dimension("InstanceId", instanceId),
                        dimension("ImageId", IMAGE_ID),
                        dimension("InstanceType", INSTANCE_TYPE)
                )
        );
    }

    public Double getDiskUsage(String instanceId) {

        return getMetric(
                "CWAgent",
                "disk_used_percent",
                List.of(
                        dimension("InstanceId", instanceId),
                        dimension("ImageId", IMAGE_ID),
                        dimension("InstanceType", INSTANCE_TYPE),
                        dimension("path", "/"),
                        dimension("device", "nvme0n1p1"),
                        dimension("fstype", "xfs")
                )
        );
    }
}
