package io.prosperr.assignment.service;

import io.prosperr.assignment.domain.Client;
import io.prosperr.assignment.domain.Member;
import java.util.List;

public record ClientView(Client client, List<Member> members) {}
