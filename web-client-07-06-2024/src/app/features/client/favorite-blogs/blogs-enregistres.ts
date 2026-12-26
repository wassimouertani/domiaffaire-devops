import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectorRef, Directive } from '@angular/core';
import { ClientService } from 'src/app/core/services/client.service';
import { ToastService } from 'src/app/core/services/toast.service';

// Enregistrer ou retirer un blog : code commun à la liste des blogs et aux favoris, avant recopié dans les deux.
@Directive()
export abstract class BlogsEnregistres {
  abstract savedBlogs: { id: string }[];

  constructor(
    protected clientService: ClientService,
    protected cdr: ChangeDetectorRef,
    protected toastService: ToastService
  ) {}

  isBlogSaved(id: string): boolean {
    return this.savedBlogs.some((blog) => blog.id === id);
  }

  toggleSave(blog: { id: string }) {
    if (this.isBlogSaved(blog.id)) {
      this.unsaveBlog(blog.id);
    } else {
      this.saveBlog(blog.id);
    }
  }

  private saveBlog(id: string) {
    this.clientService.saveBlog(id).subscribe({
      next: () => {
        this.savedBlogs.push({ id });
        this.cdr.detectChanges();
        this.toastService.showToast('success', 'Blog saved successfully');
      },
      error: (err: HttpErrorResponse) => this.afficherErreur(err),
    });
  }

  private unsaveBlog(id: string) {
    this.clientService.unSaveBlog(id).subscribe({
      next: () => {
        this.savedBlogs = this.savedBlogs.filter((blog) => blog.id !== id);
        this.toastService.showToast('warning', 'Blog unsaved successfully');
      },
      error: (err: HttpErrorResponse) => this.afficherErreur(err),
    });
  }

  private afficherErreur(err: HttpErrorResponse) {
    const messages = Object.values(err.error ?? {}).join(' ');
    this.toastService.showToast('error', `An error occurred: ${messages}`);
  }
}
