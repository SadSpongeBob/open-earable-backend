package com.openearable.api.auth.application.service

import com.openearable.api.user.interfaces.out.UserRepository
import kotlin.Throws
import org.springframework.security.core.userdetails.User
import org.springframework.security.core.userdetails.UserDetails
import org.springframework.security.core.userdetails.UserDetailsService
import org.springframework.security.core.userdetails.UsernameNotFoundException
import org.springframework.stereotype.Service

@Service
class AuthUserDetailsService(private val userRepository: UserRepository) : UserDetailsService {
    /**
     * Loads user by [emailAddress] fetching from the [UserRepository].
     *
     * Builds a [UserDetails] token using springs [User.builder]. This is an adaptation of spring's
     * native loader.
     *
     * @see UserDetails
     * @see UserDetailsService
     * @see User.builder
     * @author SadSpongeBob
     */
    @Throws(UsernameNotFoundException::class)
    override fun loadUserByUsername(emailAddress: String): UserDetails {
        val userOptional = userRepository.findByEmailAddress(emailAddress)

        when (userOptional.isPresent) {
            true -> {
                val user = userOptional.get()
                return buildUserDetails(user.userId, user.password)
            }
            false -> {
                throw UsernameNotFoundException("User with emailAddress: $emailAddress not found!")
            }
        }
    }

    /**
     * Loads user by [userId] instead, fetching from the [UserRepository].
     *
     * Builds a [UserDetails] token using springs [User.builder].
     *
     * @see loadUserByUsername
     * @see UserDetails
     * @see UserDetailsService
     * @see User.builder
     * @author SadSpongeBob
     */
    @Throws(UsernameNotFoundException::class)
    fun loadUserByUserId(userId: String): UserDetails {
        val userOptional = userRepository.findById(userId)

        when (userOptional.isPresent) {
            true -> {
                val user = userOptional.get()
                return buildUserDetails(user.userId, user.password)
            }
            false -> {
                throw UsernameNotFoundException("User with userId: $userId not found!")
            }
        }
    }

    private fun buildUserDetails(userId: String, password: String): UserDetails {
        return User.builder().username(userId).password(password).authorities(emptyList()).build()
    }
}
