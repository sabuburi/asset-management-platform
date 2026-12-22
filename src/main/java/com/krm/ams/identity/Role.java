package com.krm.ams.identity;

/**
 * System roles, ordered from least to most privileged.
 * Spring Security role hierarchy: ADMIN > STAFF > STUDENT.
 */
public enum Role {
	STUDENT,
	STAFF,
	ADMIN
}
