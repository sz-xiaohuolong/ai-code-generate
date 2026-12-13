package com.xhl.aicodegenerate.service;

import com.xhl.aicodegenerate.entity.App;
import com.xhl.aicodegenerate.entity.User;
import com.xhl.aicodegenerate.model.vo.UserVO;
import com.xhl.aicodegenerate.service.impl.AppServiceImpl;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AppViewTest {
    @Test void listUsesOneBatchQueryAndPreservesModeAndUserInformation() {
        var users = mock(UserService.class);
        var service = new AppServiceImpl();
        ReflectionTestUtils.setField(service, "userService", users);
        User owner = new User(); owner.setId(7L);
        UserVO view = new UserVO(); view.setId(7L); view.setUserName("用户甲");
        when(users.listByIds(Set.of(7L))).thenReturn(List.of(owner));
        when(users.getUserVO(owner)).thenReturn(view);
        App first = App.builder().id(1L).userId(7L).codeGenType("html").build();
        App second = App.builder().id(2L).userId(7L).codeGenType("vue_project").generationMode("workflow").build();
        var result = service.getAppVOList(List.of(first, second));
        assertEquals(2, result.size());
        assertSame(view, result.get(0).getUser());
        assertSame(view, result.get(1).getUser());
        assertEquals("standard", result.get(0).getGenerationMode());
        assertEquals("workflow", result.get(1).getGenerationMode());
        verify(users).listByIds(Set.of(7L));
        verify(users, never()).getById(any());
    }

    @Test void singleAppStillLoadsItsUserAndEmptyListDoesNotQuery() {
        var users = mock(UserService.class);
        var service = new AppServiceImpl();
        ReflectionTestUtils.setField(service, "userService", users);
        assertNull(service.getAppVO(null));
        assertTrue(service.getAppVOList(List.of()).isEmpty());
        verifyNoInteractions(users);
        User owner = new User(); owner.setId(7L);
        UserVO view = new UserVO(); view.setId(7L);
        when(users.getById(7L)).thenReturn(owner);
        when(users.getUserVO(owner)).thenReturn(view);
        assertSame(view, service.getAppVO(App.builder().id(1L).userId(7L).codeGenType("html").build()).getUser());
        verify(users).getById(7L);
    }
}
