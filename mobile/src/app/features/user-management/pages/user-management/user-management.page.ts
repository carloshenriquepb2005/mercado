import { ChangeDetectionStrategy, Component, computed, inject, signal, viewChild } from '@angular/core';
import type { OnInit } from '@angular/core';
import { Router } from '@angular/router';
import { IonContent, IonIcon, Platform } from '@ionic/angular/standalone';
import type { ViewDidEnter, ViewWillLeave } from '@ionic/angular/standalone';
import { addIcons } from 'ionicons';
import { addCircle, chevronForwardOutline, searchOutline } from 'ionicons/icons';
import { finalize, forkJoin } from 'rxjs';
import type { Subscription } from 'rxjs';
import { AuthSessionService } from '../../../../core/auth/auth-session.service';
import { NotificationService } from '../../../../core/feedback/notification.service';
import { AppError } from '../../../../core/http/app-error';
import { AppHeaderComponent } from '../../../../shared/ui/app-header/app-header.component';
import { UserFormSheetComponent } from '../../components/user-form-sheet/user-form-sheet.component';
import type { UserSavedEvent } from '../../components/user-form-sheet/user-form-sheet.component';
import { UserApiService } from '../../data-access/user-api.service';
import type { PerfilAcesso, Usuario } from '../../models/user-management';

const MANAGER_PROFILE = 2;
const ADMINISTRATOR_PROFILE = 3;
/** A tabela só é paginada quando há mais de 20 usuários no filtro atual. */
const PAGE_SIZE = 20;

function normalize(text: string): string {
  return text.normalize('NFD').replace(/\p{Diacritic}/gu, '').toLowerCase().trim();
}

@Component({
  selector: 'app-user-management-page',
  standalone: true,
  imports: [IonContent, IonIcon, AppHeaderComponent, UserFormSheetComponent],
  templateUrl: './user-management.page.html',
  styleUrl: './user-management.page.scss',
  changeDetection: ChangeDetectionStrategy.OnPush
})
export class UserManagementPage implements OnInit, ViewDidEnter, ViewWillLeave {
  private readonly api = inject(UserApiService);
  private readonly session = inject(AuthSessionService);
  private readonly router = inject(Router);
  private readonly notifications = inject(NotificationService);
  private readonly platform = inject(Platform);
  private backButtonSubscription: Subscription | null = null;

  readonly sheet = viewChild(UserFormSheetComponent);
  readonly managerProfile = MANAGER_PROFILE;
  readonly administratorProfile = ADMINISTRATOR_PROFILE;
  readonly users = signal<Usuario[]>([]);
  readonly profiles = signal<PerfilAcesso[]>([]);
  readonly loading = signal(false);
  readonly loadError = signal('');
  readonly query = signal('');
  readonly sheetOpen = signal(false);
  readonly editing = signal<Usuario | null>(null);
  readonly profileFilter = signal<number | null>(null);
  readonly pageIndex = signal(0);
  readonly pageSize = PAGE_SIZE;
  readonly currentUserCode = computed(() => this.session.user()?.codigo ?? null);
  /** Filtros rápidos: "Todos" mais um por perfil, com a quantidade de usuários de cada um. */
  readonly profileOptions = computed(() => this.profiles().map((profile) => ({
    id: profile.id,
    label: profile.descricao,
    count: this.users().filter((user) => user.perfil === profile.id).length
  })));
  readonly filtered = computed(() => {
    const term = normalize(this.query());
    const profile = this.profileFilter();
    return this.users().filter((user) =>
      (profile === null || user.perfil === profile) && (term === '' || normalize(user.nome).includes(term)));
  });
  readonly totalPages = computed(() => Math.max(1, Math.ceil(this.filtered().length / PAGE_SIZE)));
  /** Índice da página já limitado ao total (a lista pode encolher após filtrar ou recarregar). */
  readonly currentPage = computed(() => Math.min(this.pageIndex(), this.totalPages() - 1));
  readonly paginated = computed(() => this.filtered().length > PAGE_SIZE);
  readonly pageItems = computed(() => {
    const start = this.currentPage() * PAGE_SIZE;
    return this.filtered().slice(start, start + PAGE_SIZE);
  });
  readonly rangeLabel = computed(() => {
    const start = this.currentPage() * PAGE_SIZE;
    return `${start + 1}–${start + this.pageItems().length} de ${this.filtered().length}`;
  });
  readonly countLabel = computed(() => {
    const total = this.users().length;
    const shown = this.filtered().length;
    const noun = total === 1 ? 'usuário' : 'usuários';
    return shown === total ? `${total} ${noun}` : `${shown} de ${total} ${noun}`;
  });

  constructor() {
    addIcons({ addCircle, chevronForwardOutline, searchOutline });
  }

  ngOnInit(): void {
    this.load();
  }

  ionViewDidEnter(): void {
    this.backButtonSubscription?.unsubscribe();
    this.backButtonSubscription = this.platform.backButton.subscribeWithPriority(10, (processNextHandler) => {
      if (this.sheetOpen()) {
        this.sheet()?.close();
        return;
      }
      processNextHandler();
    });
  }

  ionViewWillLeave(): void {
    this.backButtonSubscription?.unsubscribe();
    this.backButtonSubscription = null;
  }

  /** `focusCode`: depois de cadastrar, mostra a página da lista em que o novo usuário está. */
  load(focusCode?: number): void {
    const credentials = this.session.adminCredentials();
    if (!credentials) {
      this.requireNewLogin();
      return;
    }

    this.loading.set(true);
    this.loadError.set('');
    forkJoin({ profiles: this.api.listarPerfis(), users: this.api.listarUsuarios(credentials) }).pipe(
      finalize(() => this.loading.set(false))
    ).subscribe({
      next: ({ profiles, users }) => {
        this.profiles.set(profiles);
        this.users.set(users);
        if (focusCode !== undefined) this.showUser(focusCode);
      },
      error: (error: unknown) => this.loadError.set(this.loadMessageFor(error))
    });
  }

  search(event: Event): void {
    this.query.set((event.target as HTMLInputElement).value);
    this.pageIndex.set(0);
  }

  /** Tocar no filtro ativo (ou em "Todos") remove o filtro. */
  selectProfile(profileId: number | null): void {
    this.profileFilter.set(profileId === this.profileFilter() ? null : profileId);
    this.pageIndex.set(0);
  }

  previousPage(): void {
    this.pageIndex.set(Math.max(0, this.currentPage() - 1));
  }

  nextPage(): void {
    this.pageIndex.set(Math.min(this.totalPages() - 1, this.currentPage() + 1));
  }

  profileLabel(profileId: number): string {
    return this.profiles().find((profile) => profile.id === profileId)?.descricao ?? `Perfil ${profileId}`;
  }

  openNew(): void {
    this.editing.set(null);
    this.sheetOpen.set(true);
  }

  openEdit(user: Usuario): void {
    this.editing.set(user);
    this.sheetOpen.set(true);
  }

  closeSheet(): void {
    this.sheetOpen.set(false);
    this.editing.set(null);
  }

  onSaved(event: UserSavedEvent): void {
    this.closeSheet();
    void this.notifications.show(
      event.created ? 'Usuário cadastrado com sucesso!' : 'Usuário atualizado com sucesso!',
      { color: 'success' });
    this.load(event.created ? event.user.codigo : undefined);
  }

  /** Vai para a página em que o usuário aparece, limpando a busca e o filtro se o esconderem. */
  private showUser(code: number): void {
    if (!this.filtered().some((user) => user.codigo === code)) {
      this.query.set('');
      this.profileFilter.set(null);
    }
    const index = this.filtered().findIndex((user) => user.codigo === code);
    if (index >= 0) this.pageIndex.set(Math.floor(index / PAGE_SIZE));
  }

  requireNewLogin(): void {
    this.session.end();
    void this.notifications.show('Entre novamente para gerenciar usuários.', { duration: 3200 });
    void this.router.navigateByUrl('/login', { replaceUrl: true });
  }

  private loadMessageFor(error: unknown): string {
    if (!(error instanceof AppError)) return 'Não foi possível carregar os usuários.';
    switch (error.status) {
      case 401: return 'Não foi possível validar o administrador. Entre novamente para continuar.';
      case 403: return 'Você não tem permissão para ver os usuários.';
      default: return error.userMessage;
    }
  }
}
