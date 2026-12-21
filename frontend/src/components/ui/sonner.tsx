"use client";

// Container dos toasts (sonner). Para mostrar um: import { toast } from "sonner"; toast.success("...").

import { Toaster as Sonner, type ToasterProps } from "sonner";

export function Toaster(props: ToasterProps) {
  return (
    <Sonner
      className="toaster group"
      richColors
      position="top-right"
      {...props}
    />
  );
}
