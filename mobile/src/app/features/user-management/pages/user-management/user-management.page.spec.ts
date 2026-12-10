import { TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';
import { Platform, provideIonicAngular } from '@ionic/angular/standalone';
import { of, throwError } from 'rxjs';
import type { Subscription } from 'rxjs';
import { AuthSessionService } from '../../../../core/auth/auth-session.service';
import { NotificationService } from '../../../../core/feedback/notification.service';
import { AppError } from '../../../../core/http/app-error';
import { UserApiService } from '../../data-access/user-api.service';
import type { Usuario } from '../../models/user-management';
import { UserManagementPage } from './user-management.page';

describe('UserManagementPage', () => {
  const api = jasmine.createSpyObj<UserApiService>('api', ['listarPerfis', 'listarUsuarios']);
  const session = jasmine.createSpyObj<AuthSessionService>('session', ['adminCredentials', 'end', 'user']);
  const router = jasmine.createSpyObj<Router>('router', ['navigateByUrl']);
  const notifications = jasmine.createSpyObj<NotificationService>('notifications', ['show']);
  const backSubscription = jasmine.createSpyObj<Subscription>('backSubscription', ['unsubscribe']);
  const backButton = { subscribeWithPriority: jasmine.createSpy().and.returnValue(backSubscription) };
  const credentials = { username: 'ADMIN', password: 'segredo' };
  const profiles = [{ id: 1, descricao: 'Usuário' }, { id: 2, descricao: 'Gerencial' }, { id: 3, descricao: 'Admin' }];
  const users: Usuario[] = [
    { codigo: 7, nome: 'ANA PAULA', perfil: 2 },
    { codigo: 1, nome: 'ADMIN', perfil: 3 },
    { codigo: 9, nome: 'JOSÉ', perfil: 1 }
  ];

  function createPage(): UserManagementPage {
    const page = TestBed.createComponent(UserManagementPage).componentInstance;
    page.ngOnInit();
    return page;
  }

  beforeEach(() => {
    api.listarPerfis.and.returnValue(of(profiles));
    api.listarUsuarios.and.returnValue(of(users));
    session.adminCredentials.and.returnValue(credentials);
    session.user.and.returnValue({ codigo: 1, username: 'ADMIN', displayName: 'ADMIN', perfil: 3 });
    router.navigateByUrl.and.resolveTo(true);
    notifications.show.and.resolveTo();
    TestBed.configureTestingModule({
      imports: [UserManagementPage],
      providers: [provideIonicAngular(),
        { provide: UserApiService, useValue: api },
        { provide: AuthSessionService, useValue: session },
        { provide: Router, useValue: router },
        { provide: NotificationService, useValue: notifications },
        { provide: Platform, useValue: { backButton } }]
    });
  });

  afterEach(() => {
    for (const spy of [api.listarPerfis, api.listarUsuarios, session.adminCredentials, session.end,
      router.navigateByUrl, notifications.show, backButton.subscribeWithPriority, backSubscription.unsubscribe]) {
      spy.calls.reset();
    }
  });

  it('carrega perfis e usuários com as credenciais do administrador', () => {
    const page = createPage();
    expect(api.listarUsuarios).toHaveBeenCalledWith(credentials);
    expect(page.users()).toEqual(users);
    expect(page.profiles()).toEqual(profiles);
    expect(page.loading()).toBeFalse();
    expect(page.loadError()).toBe('');
    expect(page.countLabel()).toBe('3 usuários');
  });

  it('exige novo login quando a senha do administrador não está em memória', () => {
    session.adminCredentials.and.returnValue(null);
    createPage();
    expect(api.listarUsuarios).not.toHaveBeenCalled();
    expect(session.end).toHaveBeenCalled();
    expect(notifications.show).toHaveBeenCalledWith('Entre novamente para gerenciar usuários.', { duration: 3200 });
    expect(router.navigateByUrl).toHaveBeenCalledWith('/login', { replaceUrl: true });
  });

  it('traduz o perfil e identifica o usuário logado', () => {
    const page = createPage();
    expect(page.profileLabel(2)).toBe('Gerencial');
    expect(page.profileLabel(9)).toBe('Perfil 9');
    expect(page.currentUserCode()).toBe(1);

    session.user.and.returnValue(null);
    expect(TestBed.createComponent(UserManagementPage).componentInstance.currentUserCode()).toBeNull();
  });

  it('diferencia pela cor os perfis usuário, gerencial e administrador', () => {
    // O cabeçalho renderizado usa o NavController do Ionic, que assina os eventos do roteador.
    Object.defineProperty(router, 'events', { value: of(), configurable: true });
    const fixture = TestBed.createComponent(UserManagementPage);
    fixture.detectChanges();
    const chips = Array.from((fixture.nativeElement as HTMLElement).querySelectorAll('.chip'));

    expect(chips.map((chip) => [chip.textContent?.trim(), chip.classList.contains('manager'), chip.classList.contains('admin')]))
      .toEqual([['Gerencial', true, false], ['Admin', false, true], ['Usuário', false, false]]);
  });

  it('filtra por nome ignorando maiúsculas e acentos e atualiza o contador', () => {
    const page = createPage();
    page.search({ target: { value: 'jose' } } as unknown as Event);
    expect(page.filtered()).toEqual([users[2]]);
    expect(page.countLabel()).toBe('1 de 3 usuários');

    page.search({ target: { value: '  ana ' } } as unknown as Event);
    expect(page.filtered()).toEqual([users[0]]);

    page.search({ target: { value: 'zzz' } } as unknown as Event);
    expect(page.filtered()).toEqual([]);

    page.search({ target: { value: '' } } as unknown as Event);
    expect(page.filtered().length).toBe(3);
  });

  it('oferece filtros rápidos por perfil com a quantidade de usuários de cada um', () => {
    const page = createPage();
    expect(page.profileOptions()).toEqual([
      { id: 1, label: 'Usuário', count: 1 },
      { id: 2, label: 'Gerencial', count: 1 },
      { id: 3, label: 'Admin', count: 1 }
    ]);
    expect(page.profileFilter()).toBeNull();
  });

  it('filtra por perfil, combina com a busca e remove o filtro ao tocar de novo', () => {
    const page = createPage();
    page.selectProfile(2);
    expect(page.filtered()).toEqual([users[0]]);
    expect(page.countLabel()).toBe('1 de 3 usuários');

    page.search({ target: { value: 'admin' } } as unknown as Event);
    expect(page.filtered()).toEqual([]);

    page.search({ target: { value: 'ana' } } as unknown as Event);
    expect(page.filtered()).toEqual([users[0]]);

    page.selectProfile(2);
    expect(page.profileFilter()).toBeNull();
    expect(page.filtered()).toEqual([users[0]]);
  });

  it('"Todos" limpa o filtro de perfil ativo', () => {
    const page = createPage();
    page.selectProfile(1);
    page.selectProfile(null);
    expect(page.profileFilter()).toBeNull();
    expect(page.filtered().length).toBe(3);
  });

  describe('paginação', () => {
    const many = (total: number): Usuario[] =>
      Array.from({ length: total }, (_, index) => ({
        codigo: index + 100, nome: `USUARIO ${String(index + 1).padStart(2, '0')}`, perfil: index % 2 === 0 ? 1 : 2
      }));

    it('não pagina com até 20 usuários', () => {
      api.listarUsuarios.and.returnValue(of(many(20)));
      const page = createPage();
      expect(page.paginated()).toBeFalse();
      expect(page.totalPages()).toBe(1);
      expect(page.pageItems().length).toBe(20);
    });

    it('pagina de 20 em 20 a partir de 21 usuários e limita a navegação', () => {
      api.listarUsuarios.and.returnValue(of(many(45)));
      const page = createPage();
      expect(page.paginated()).toBeTrue();
      expect(page.totalPages()).toBe(3);
      expect(page.pageItems().length).toBe(20);
      expect(page.rangeLabel()).toBe('1–20 de 45');

      page.previousPage();
      expect(page.currentPage()).toBe(0);

      page.nextPage();
      expect(page.rangeLabel()).toBe('21–40 de 45');
      page.nextPage();
      expect(page.rangeLabel()).toBe('41–45 de 45');
      expect(page.pageItems().length).toBe(5);
      page.nextPage();
      expect(page.currentPage()).toBe(2);

      page.previousPage();
      expect(page.currentPage()).toBe(1);
      expect(page.pageItems()[0].nome).toBe('USUARIO 21');
    });

    it('depois de cadastrar, mostra a página em que o novo usuário está', () => {
      const before = many(30);
      api.listarUsuarios.and.returnValue(of(before));
      const page = createPage();
      page.nextPage();
      expect(page.currentPage()).toBe(1);

      // O novo usuário entra no começo da ordem alfabética, na página 1.
      const created: Usuario = { codigo: 999, nome: 'AAA NOVO', perfil: 1 };
      api.listarUsuarios.and.returnValue(of([created, ...before]));
      page.onSaved({ user: created, created: true });

      expect(page.currentPage()).toBe(0);
      expect(page.pageItems().some((user) => user.codigo === 999)).toBeTrue();
    });

    it('depois de cadastrar, limpa a busca e o filtro que esconderiam o novo usuário', () => {
      const before = many(30);
      api.listarUsuarios.and.returnValue(of(before));
      const page = createPage();
      page.search({ target: { value: 'usuario 2' } } as unknown as Event);
      page.selectProfile(2);

      const created: Usuario = { codigo: 999, nome: 'ZECA', perfil: 1 };
      api.listarUsuarios.and.returnValue(of([...before, created]));
      page.onSaved({ user: created, created: true });

      expect(page.query()).toBe('');
      expect(page.profileFilter()).toBeNull();
      expect(page.pageItems().some((user) => user.codigo === 999)).toBeTrue();
    });

    it('volta à primeira página ao buscar ou filtrar', () => {
      api.listarUsuarios.and.returnValue(of(many(45)));
      const page = createPage();
      page.nextPage();
      page.search({ target: { value: 'usuario' } } as unknown as Event);
      expect(page.currentPage()).toBe(0);

      page.nextPage();
      page.selectProfile(2);
      expect(page.currentPage()).toBe(0);
      expect(page.filtered().length).toBe(22);
      expect(page.paginated()).toBeTrue();
      expect(page.totalPages()).toBe(2);
    });

    it('remove a paginação quando o filtro deixa até 20 usuários', () => {
      api.listarUsuarios.and.returnValue(of(many(45)));
      const page = createPage();
      page.search({ target: { value: 'usuario 0' } } as unknown as Event);
      expect(page.filtered().length).toBe(9);
      expect(page.paginated()).toBeFalse();
      expect(page.rangeLabel()).toBe('1–9 de 9');
    });

    it('ajusta a página atual quando a lista encolhe após recarregar', () => {
      api.listarUsuarios.and.returnValue(of(many(45)));
      const page = createPage();
      page.nextPage();
      page.nextPage();
      expect(page.currentPage()).toBe(2);

      api.listarUsuarios.and.returnValue(of(many(25)));
      page.load();
      expect(page.totalPages()).toBe(2);
      expect(page.currentPage()).toBe(1);
      expect(page.pageItems().length).toBe(5);
    });
  });

  it('usa o singular com um único usuário', () => {
    api.listarUsuarios.and.returnValue(of([users[1]]));
    expect(createPage().countLabel()).toBe('1 usuário');
  });

  it('mostra erros de carga por status e permite tentar novamente', () => {
    const cases: [number, string][] = [
      [401, 'Não foi possível validar o administrador. Entre novamente para continuar.'],
      [403, 'Você não tem permissão para ver os usuários.'],
      [503, 'Servidor ou banco de dados indisponível.']
    ];
    const page = createPage();
    for (const [status, message] of cases) {
      api.listarUsuarios.and.returnValue(throwError(() => new AppError(status, 'Servidor ou banco de dados indisponível.')));
      page.load();
      expect(page.loadError()).toBe(message);
    }

    api.listarUsuarios.and.returnValue(throwError(() => new Error('falha')));
    page.load();
    expect(page.loadError()).toBe('Não foi possível carregar os usuários.');

    api.listarUsuarios.and.returnValue(of(users));
    page.load();
    expect(page.loadError()).toBe('');
    expect(page.users()).toEqual(users);
  });

  it('abre a folha em modo cadastro e em modo edição e fecha sem recarregar', () => {
    const page = createPage();
    api.listarUsuarios.calls.reset();

    page.openNew();
    expect(page.sheetOpen()).toBeTrue();
    expect(page.editing()).toBeNull();

    page.openEdit(users[0]);
    expect(page.editing()).toEqual(users[0]);

    page.closeSheet();
    expect(page.sheetOpen()).toBeFalse();
    expect(page.editing()).toBeNull();
    expect(api.listarUsuarios).not.toHaveBeenCalled();
  });

  it('recarrega a lista e avisa depois de cadastrar ou editar', () => {
    const page = createPage();
    page.openNew();
    api.listarUsuarios.calls.reset();

    page.onSaved({ user: { codigo: 60, nome: 'MARIA', perfil: 1 }, created: true });
    expect(page.sheetOpen()).toBeFalse();
    expect(notifications.show).toHaveBeenCalledWith('Usuário cadastrado com sucesso!', { color: 'success' });
    expect(api.listarUsuarios).toHaveBeenCalledTimes(1);

    page.onSaved({ user: users[0], created: false });
    expect(notifications.show).toHaveBeenCalledWith('Usuário atualizado com sucesso!', { color: 'success' });
    expect(api.listarUsuarios).toHaveBeenCalledTimes(2);
  });

  it('fecha a folha com o botão voltar do Android e deixa a navegação padrão quando fechada', () => {
    const page = createPage();
    page.ionViewDidEnter();
    expect(backButton.subscribeWithPriority).toHaveBeenCalledWith(10, jasmine.any(Function));
    const handleBackButton = backButton.subscribeWithPriority.calls.mostRecent().args[1];

    const processNext = jasmine.createSpy('processNext');
    handleBackButton(processNext);
    expect(processNext).toHaveBeenCalledTimes(1);

    page.sheetOpen.set(true);
    const closeSheet = jasmine.createSpy('close');
    spyOn(page, 'sheet').and.returnValue({ close: closeSheet } as never);
    handleBackButton(processNext);
    expect(closeSheet).toHaveBeenCalledTimes(1);
    expect(processNext).toHaveBeenCalledTimes(1);

    page.ionViewDidEnter();
    expect(backSubscription.unsubscribe).toHaveBeenCalledTimes(1);
    page.ionViewWillLeave();
    expect(backSubscription.unsubscribe).toHaveBeenCalledTimes(2);
  });
});
