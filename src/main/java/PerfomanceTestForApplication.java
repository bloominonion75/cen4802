package main.java;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

public class PerfomanceTestForApplication {
	
	private static final String DEFAULT_URL = "http://localhost:8081/";

	public static void main(String[] args) {
		
		int totalRequests = args.length > 0
				? Integer.parseInt(args[0]) : 100;
		int people = args.length > 1
				? Integer.parseInt(args[1]) : 5;
		
		String url = args.length > 2 ? args[2] : DEFAULT_URL;
		
		if (totalRequests <= 0 || people <= 0) {
			throw new IllegalArgumentException("Requests and people MUST be greater than 0, try again :( ");
		}
		
		HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
		
		ExecutorService executor = Executors.newFixedThreadPool(people);
		
		List<Callable<RequestResult>> tasks = new ArrayList<>();
		
		for (int i = 0; i < totalRequests; i++) {
			tasks.add(() -> {
				long start = System.nanoTime();
				
				try {
					HttpRequest request = HttpRequest.newBuilder().uri(URI.create(url)).timeout(Duration.ofSeconds(10)).GET().build();
					
					HttpResponse<Void> response = client.send(request, HttpResponse.BodyHandlers.discarding());
					
					long elapsed = System.nanoTime() - start;
					
					boolean success = response.statusCode() == 200;
					
					return new RequestResult(success, elapsed);
					
				} catch (Exception e) {
					long elapsed = System.nanoTime() - start;
					return new RequestResult(false, elapsed);
				}
			});
		}

		long testStart = System.nanoTime();
		
		List<Future<RequestResult>> results = null;
		try {
			results = executor.invokeAll(tasks);
		} catch (InterruptedException e) {
			// TODO Auto-generated catch block
			e.printStackTrace();
		}
		
		long testEnd = System.nanoTime();
		
		int successful = 0;
		int failed = 0;
		long totalResponseTime = 0;
		
		List<Long> responseTimes = new ArrayList<>();
		
		for (Future<RequestResult> future : results) {
			RequestResult result = null;
			try {
				result = future.get();
			} catch (InterruptedException e) {
				// TODO Auto-generated catch block
				e.printStackTrace();
			} catch (ExecutionException e) {
				// TODO Auto-generated catch block
				e.printStackTrace();
			}
			
			responseTimes.add(result.responseTime);
			totalResponseTime += result.responseTime;
			
			if (result.success) {
				successful++;
			} else {
				failed++;
			}
		}
		
		Collections.sort(responseTimes);
		
		double totalSeconds = (testEnd - testStart) / 1_000_000_000.0;
		double averageMs = totalResponseTime / 1_000_000.0 / totalRequests;
		int p95Index = (int) Math.ceil(responseTimes.size() * 0.95) - 1;
		double p95Ms = responseTimes.get(p95Index) / 1_000_000.0;
		double requestsPerSecond = totalRequests / totalSeconds;
		
		System.out.println("My Task Manager Performance Test");
		System.out.println();
		System.out.println("URL: " + url);
		System.out.println("Total requests: " + totalRequests);
		System.out.println("Concurrent users: " + people);
		System.out.println("Successful requests: " + successful);
		System.out.println("Failed requests: " + failed);
		System.out.printf("Average response time: %.2f ms%n", averageMs);
		System.out.printf("The 95th percentile: %.2f ms%n", p95Ms);
		System.out.printf("Requests per second: %.2f%n", requestsPerSecond);
		
		if (failed > 0) {
			throw new RuntimeException("Performance test failed: some of the requests were unsuccessful, sorry :(");
		}
}

private static class RequestResult {
	boolean success;
	long responseTime;
	
	RequestResult(boolean success, long responseTime) {
		this.success = success;
		this.responseTime = responseTime;
	}
}
}


