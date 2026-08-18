package io.github.sindhunaydu.dependencydoc;

import io.github.sindhunaydu.dependencydoc.tools.DependencyTools;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.ai.tool.method.MethodToolCallbackProvider;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
public class DependencyDocApplication {

	public static void main(String[] args) {
		SpringApplication.run(DependencyDocApplication.class, args);
	}

	@Bean
	public ToolCallbackProvider dependencyToolCallbacks(DependencyTools tools) {
		return MethodToolCallbackProvider.builder()
				.toolObjects(tools)
				.build();
	}
}
