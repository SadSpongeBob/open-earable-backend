package com.openearable.api

import org.springframework.boot.fromApplication
import org.springframework.boot.with


fun main(args: Array<String>) {
	fromApplication<OpenEarableApplication>().with(TestcontainersConfiguration::class).run(*args)
}
