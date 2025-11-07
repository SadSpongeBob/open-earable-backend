package com.openearable.api

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication

@SpringBootApplication
class OpenEarableApplication

fun main(args: Array<String>) {
	runApplication<OpenEarableApplication>(*args)
}
